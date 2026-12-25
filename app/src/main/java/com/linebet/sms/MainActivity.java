package com.linebet.sms;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.webkit.CookieManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebStorage;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.webkit.WebViewDatabase;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

public class MainActivity extends Activity {
    private static final String URL = "https://linebet.com/en/registration";
    private static final String[] SOLVER_URLS = {
            "https://raw.githubusercontent.com/Cryptoistaken/linebet-sms-app/main/app/src/main/assets/solver.js",
            "https://cdn.jsdelivr.net/gh/Cryptoistaken/linebet-sms-app@main/app/src/main/assets/solver.js"
    };
    private WebView web;
    private EditText phone;
    private TextView status;
    private String assetSolver = "";
    private String solverJs = "";
    private String pendingNumber = null;
    private boolean pageLoaded = false;
    private boolean pageReady = false;
    private final Handler main = new Handler(Looper.getMainLooper());

    class Bridge {
        @JavascriptInterface
        public void status(String msg) {
            runOnUiThread(() -> status.setText(msg == null ? "" : msg));
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        phone = findViewById(R.id.phone);
        status = findViewById(R.id.status);
        web = findViewById(R.id.web);

        assetSolver = readAsset("solver.js");
        SharedPreferences prefs = getSharedPreferences("linebet", MODE_PRIVATE);
        solverJs = prefs.getString("solver_js", "");
        if (solverJs == null || solverJs.length() < 200) solverJs = assetSolver;

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setJavaScriptCanOpenWindowsAutomatically(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setUserAgentString("Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/138.0.0.0 Mobile Safari/537.36");
        web.setBackgroundColor(0xFFFFFFFF);

        CookieManager cm = CookieManager.getInstance();
        cm.setAcceptCookie(true);
        cm.setAcceptThirdPartyCookies(web, true);

        web.addJavascriptInterface(new Bridge(), "Android");
        web.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageStarted(WebView view, String url, Bitmap favicon) {
                pageLoaded = false;
                pageReady = false;
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                if (url != null && url.contains("linebet.com")) {
                    pageLoaded = true;
                    pageReady = false;
                    status.setText("Loading solver...");
                    fetchLatestSolverAndInject(view);
                }
            }
        });

        Button register = findViewById(R.id.register);
        register.setOnClickListener(v -> onRegister());

        Button clear = findViewById(R.id.clear);
        clear.setOnClickListener(v -> clearAllBrowserData());

        web.loadUrl(URL);
    }

    private String readAsset(String name) {
        try (InputStream in = getAssets().open(name)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            return out.toString("UTF-8");
        } catch (Exception e) {
            return "";
        }
    }

    private String fetchText(String urlStr) {
        HttpURLConnection c = null;
        try {
            URL u = new URL(urlStr);
            c = (HttpURLConnection) u.openConnection();
            c.setConnectTimeout(5000);
            c.setReadTimeout(5000);
            c.setInstanceFollowRedirects(true);
            c.setRequestProperty("Cache-Control", "no-cache");
            c.setRequestProperty("User-Agent", "LineBetSmsApp/1.0");
            if (c.getResponseCode() != 200) return null;
            try (InputStream in = c.getInputStream()) {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                return out.toString("UTF-8");
            }
        } catch (Exception e) {
            return null;
        } finally {
            if (c != null) c.disconnect();
        }
    }

    private void fetchLatestSolverAndInject(WebView view) {
        new Thread(() -> {
            String remote = null;
            for (String u : SOLVER_URLS) {
                String t = fetchText(u + "?t=" + System.currentTimeMillis());
                if (t != null && t.length() > 200 && t.contains("__lbSend")) {
                    remote = t;
                    break;
                }
            }
            final String got = remote;
            runOnUiThread(() -> {
                if (got != null) {
                    solverJs = got;
                    getSharedPreferences("linebet", MODE_PRIVATE).edit().putString("solver_js", got).apply();
                } else if (solverJs == null || solverJs.length() < 200) {
                    solverJs = assetSolver;
                }
                view.evaluateJavascript(solverJs, null);
                pageReady = true;
                if (pendingNumber != null) {
                    final String n = pendingNumber;
                    pendingNumber = null;
                    main.postDelayed(() -> sendToSolver(n), 600);
                }
            });
        }).start();
    }

    private void onRegister() {
        String digits = phone.getText().toString().replaceAll("\\D", "");
        if (digits.startsWith("213")) digits = digits.substring(3);
        if (digits.startsWith("0")) digits = digits.substring(1);
        if (digits.length() < 8 || digits.length() > 10) {
            status.setText("Enter a valid phone number (e.g. 668330846)");
            return;
        }
        final String national = digits;
        String cur = web.getUrl();
        if (!pageLoaded || cur == null || !cur.contains("/registration")) {
            pendingNumber = national;
            status.setText("Opening signup page...");
            web.loadUrl(URL);
            return;
        }
        if (!pageReady) {
            pendingNumber = national;
            status.setText("Preparing solver...");
            return;
        }
        sendToSolver(national);
    }

    private void sendToSolver(String national) {
        status.setText("Starting...");
        String js = "window.__lbSend ? window.__lbSend('" + national + "') : Android.status('Solver not loaded')";
        web.evaluateJavascript(js, null);
    }

    private void clearAllBrowserData() {
        status.setText("Clearing browser data...");
        String js = "(function(){try{localStorage.clear();sessionStorage.clear();}catch(e){}" +
                "try{if(indexedDB&&indexedDB.databases){indexedDB.databases().then(function(ds){ds.forEach(function(d){try{indexedDB.deleteDatabase(d.name)}catch(e){}})})}}catch(e){}" +
                "try{if(window.caches){caches.keys().then(function(ks){ks.forEach(function(k){try{caches.delete(k)}catch(e){}})})}}catch(e){}" +
                "try{if(navigator.serviceWorker&&navigator.serviceWorker.getRegistrations){navigator.serviceWorker.getRegistrations().then(function(rs){rs.forEach(function(r){try{r.unregister()}catch(e){}})})}}catch(e){}" +
                "return 'ok';})()";
        web.evaluateJavascript(js, null);
        main.postDelayed(() -> {
            try {
                CookieManager cm = CookieManager.getInstance();
                cm.removeAllCookies(null);
                cm.flush();
                WebStorage.getInstance().deleteAllData();
                web.clearCache(true);
                web.clearHistory();
                web.clearFormData();
                web.clearSslPreferences();
                WebViewDatabase db = WebViewDatabase.getInstance(this);
                db.clearFormData();
                db.clearHttpAuthUsernamePassword();
                pageLoaded = false;
                pageReady = false;
                web.loadUrl("about:blank");
                main.postDelayed(() -> {
                    web.loadUrl(URL);
                    status.setText("Browser data cleared - reloading LineBet");
                }, 500);
            } catch (Exception e) {
                status.setText("Clear failed: " + e.getMessage());
            }
        }, 700);
    }

    @Override
    public void onBackPressed() {
        if (web != null && web.canGoBack()) web.goBack();
        else super.onBackPressed();
    }
}
