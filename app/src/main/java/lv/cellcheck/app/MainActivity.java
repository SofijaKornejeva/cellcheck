package lv.cellcheck.app;

import android.app.Activity;
import android.graphics.Color;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkRequest;
import android.os.Bundle;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebView;
import android.webkit.WebViewClient;

public class MainActivity extends Activity {
    static final String URL = "http://192.168.4.1/";
    WebView web;

    static final String OFFLINE = "<html><head><meta name=viewport content='width=device-width,initial-scale=1'>"
        + "<style>body{margin:0;background:#0f1720;color:#e8eef5;font-family:sans-serif;display:flex;align-items:center;justify-content:center;height:100vh;text-align:center}"
        + "div{padding:24px}h1{font-size:28px}p{color:#8aa0b4}a{display:inline-block;margin-top:16px;padding:16px 28px;border-radius:16px;"
        + "background:linear-gradient(135deg,#22c55e,#0ea5e9);color:#fff;font-weight:bold;text-decoration:none;font-size:18px}</style></head>"
        + "<body><div><h1>&#9889; CellCheck</h1><p>Connect your phone to the Wi-Fi network<br><b>CellCheck</b> (password: cellcheck)</p>"
        + "<a href='" + URL + "'>Connect</a></div></body></html>";

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setStatusBarColor(Color.parseColor("#0F1720"));
        web = new WebView(this);
        web.setBackgroundColor(Color.parseColor("#0F1720"));
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setDomStorageEnabled(true);
        web.setWebViewClient(new WebViewClient() {
            @Override
            public void onReceivedError(WebView v, WebResourceRequest req, WebResourceError err) {
                if (req.isForMainFrame()) v.loadDataWithBaseURL(URL, OFFLINE, "text/html", "utf-8", null);
            }
        });
        setContentView(web);
        bindToWifi();
        web.loadUrl(URL);
    }

    void bindToWifi() {
        try {
            final ConnectivityManager cm = (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
            NetworkRequest r = new NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI).build();
            cm.requestNetwork(r, new ConnectivityManager.NetworkCallback() {
                @Override
                public void onAvailable(Network n) {
                    cm.bindProcessToNetwork(n);
                    runOnUiThread(() -> web.loadUrl(URL));
                }
            });
        } catch (Exception ignored) { }
    }

    @Override
    public void onBackPressed() {
        if (web.canGoBack()) web.goBack(); else super.onBackPressed();
    }
}
