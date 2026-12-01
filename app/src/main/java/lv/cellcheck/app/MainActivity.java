package lv.cellcheck.app;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothManager;
import android.bluetooth.BluetoothSocket;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.webkit.JavascriptInterface;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.util.UUID;

public class MainActivity extends Activity {
    static final UUID SPP = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB");
    WebView web;
    volatile BluetoothSocket sock;
    volatile OutputStream out;

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setStatusBarColor(Color.parseColor("#0F1720"));
        getWindow().setNavigationBarColor(Color.parseColor("#0F1720"));
        web = new WebView(this);
        web.setBackgroundColor(Color.parseColor("#0F1720"));
        web.getSettings().setJavaScriptEnabled(true);
        web.setWebViewClient(new WebViewClient());
        web.addJavascriptInterface(this, "Android");
        setContentView(web);
        web.loadUrl("file:///android_asset/index.html");
        if (Build.VERSION.SDK_INT >= 31) {
            requestPermissions(new String[]{Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN}, 1);
        } else {
            requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION}, 1);
        }
    }

    void js(final String fn, final String arg) {
        runOnUiThread(() -> web.evaluateJavascript(fn + "(" + JSONObject.quote(arg) + ")", null));
    }

    @JavascriptInterface
    public void openBtSettings() {
        startActivity(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS));
    }

    @JavascriptInterface
    @SuppressLint("MissingPermission")
    public void connect() {
        new Thread(() -> {
            try {
                if (Build.VERSION.SDK_INT >= 31 && checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
                    js("onConn", "noperm");
                    runOnUiThread(() -> requestPermissions(new String[]{Manifest.permission.BLUETOOTH_CONNECT}, 1));
                    return;
                }
                BluetoothManager bm = (BluetoothManager) getSystemService(BLUETOOTH_SERVICE);
                BluetoothAdapter ad = bm.getAdapter();
                if (ad == null || !ad.isEnabled()) { js("onConn", "btoff"); return; }
                BluetoothDevice dev = null;
                for (BluetoothDevice d : ad.getBondedDevices()) {
                    String n = d.getName();
                    if (n != null && n.toLowerCase().contains("cellcheck")) { dev = d; break; }
                }
                if (dev == null) { js("onConn", "notpaired"); return; }
                js("onConn", "connecting");
                closeSock();
                try { ad.cancelDiscovery(); } catch (Exception ignored) { }
                BluetoothSocket s = null;
                for (int attempt = 0; attempt < 3 && s == null; attempt++) {
                    BluetoothSocket t = null;
                    try {
                        if (attempt == 0) t = dev.createRfcommSocketToServiceRecord(SPP);
                        else if (attempt == 1) t = dev.createInsecureRfcommSocketToServiceRecord(SPP);
                        else t = (BluetoothSocket) dev.getClass().getMethod("createRfcommSocket", int.class).invoke(dev, 1);
                        t.connect();
                        s = t;
                    } catch (Exception e) {
                        js("onLog", "Try " + (attempt + 1) + " failed: " + e.getMessage());
                        try { if (t != null) t.close(); } catch (Exception ignored) { }
                    }
                }
                if (s == null) throw new Exception("could not connect. Is the board on and flashed with the Bluetooth firmware?");
                sock = s;
                out = s.getOutputStream();
                js("onConn", "connected");
                BufferedReader in = new BufferedReader(new InputStreamReader(s.getInputStream()));
                String line;
                while ((line = in.readLine()) != null) {
                    line = line.trim();
                    if (line.isEmpty()) continue;
                    if (line.startsWith("{")) js("onStatus", line);
                    else js("onLog", line.startsWith("#") ? line.substring(1) : line);
                }
            } catch (Exception e) {
                js("onLog", "Bluetooth: " + e.getMessage());
            }
            closeSock();
            js("onConn", "disconnected");
        }).start();
    }

    @JavascriptInterface
    public void send(final String c) {
        new Thread(() -> {
            try {
                OutputStream o = out;
                if (o == null) { js("onConn", "disconnected"); return; }
                o.write(c.getBytes());
                o.flush();
            } catch (Exception e) {
                js("onLog", "Send failed: " + e.getMessage());
                closeSock();
                js("onConn", "disconnected");
            }
        }).start();
    }

    void closeSock() {
        try { if (sock != null) sock.close(); } catch (Exception ignored) { }
        sock = null; out = null;
    }

    @Override
    protected void onDestroy() { closeSock(); super.onDestroy(); }
}
