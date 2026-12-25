package com.linebet.sms;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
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

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

public class MainActivity extends Activity {
    private static final String URL = "https://linebet.com/en/registration";
    private static final String CONFIG_URL = "https://raw.githubusercontent.com/Cryptoistaken/linebet-sms-app/main/config.json";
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

    private String backendUrl = "http://192.168.10.18:8787";
    private boolean autoMode = false;
    private int autoJobId = -1;
    private String autoNational = "";
    private String lastOtpKey = "";
    private String lastCredsKey = "";
    private String finishedKey = "";
    private boolean pollBusy = false;

    private final Handler main = new Handler(Looper.getMainLooper());

    class Bridge {
        @JavascriptInterface
        public void status(String msg) {
            runOnUiThread(() -> status.setText(msg == null ? "" : msg));
        }

        @JavascriptInterface
        public void event(String type, String data) {
            runOnUiThread(() -> onSolverEvent(type == null ? "" : type, data == null ? "" : data));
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
        backendUrl = prefs.getString("backend_url", backendUrl);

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
        clear.setOnClickListener(v -> onClearPressed());
        Button start = findViewById(R.id.start);
        start.setOnClickListener(v -> onStartPressed());
        Button stop = findViewById(R.id.stop);
        stop.setOnClickListener(v -> onStopPressed());

        web.loadUrl("about:blank");
        status.setText("Ready. Enter number and press Register, or Start.");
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

    private String httpRequest(String method, String urlStr, String body) {
        HttpURLConnection c = null;
        try {
            URL u = new URL(urlStr);
            c = (HttpURLConnection) u.openConnection();
            c.setRequestMethod(method);
            c.setConnectTimeout(6000);
            c.setReadTimeout(8000);
            c.setInstanceFollowRedirects(true);
            c.setRequestProperty("Cache-Control", "no-cache");
            c.setRequestProperty("User-Agent", "LineBetSmsApp/1.0");
            if (body != null) {
                c.setDoOutput(true);
                c.setRequestProperty("Content-Type", "application/json");
                try (OutputStream os = c.getOutputStream()) {
                    os.write(body.getBytes(StandardCharsets.UTF_8));
                }
            }
            int code = c.getResponseCode();
            InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream();
            if (in == null) return null;
            try (InputStream is = in) {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                int n;
                while ((n = is.read(buf)) > 0) out.write(buf, 0, n);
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
                String t = httpRequest("GET", u + "?t=" + System.currentTimeMillis(), null);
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
                    main.postDelayed(() -> sendToSolver(n), 700);
                }
            });
        }).start();
    }

    private void onRegister() {
        autoMode = false;
        main.removeCallbacks(pollTick);
        String digits = cleanNumber(phone.getText().toString());
        if (digits == null) {
            status.setText("Enter a valid phone number (e.g. 668330846)");
            return;
        }
        String cur = web.getUrl();
        pendingNumber = digits;
        if (!pageLoaded || cur == null || !cur.contains("/registration")) {
            status.setText("Opening signup page...");
            clearBrowserInternal(true);
            return;
        }
        if (!pageReady) {
            status.setText("Preparing solver...");
            return;
        }
        pendingNumber = null;
        sendToSolver(digits);
    }

    private String cleanNumber(String raw) {
        String digits = raw == null ? "" : raw.replaceAll("\\D", "");
        if (digits.startsWith("213")) digits = digits.substring(3);
        if (digits.startsWith("0")) digits = digits.substring(1);
        if (digits.length() < 8 || digits.length() > 10) return null;
        return digits;
    }

    private void sendToSolver(String national) {
        status.setText("Starting...");
        String js = "window.__lbSend ? window.__lbSend('" + national + "') : Android.status('Solver not loaded')";
        web.evaluateJavascript(js, null);
    }

    private void onClearPressed() {
        autoMode = false;
        main.removeCallbacks(pollTick);
        pendingNumber = null;
        web.evaluateJavascript("window.__lbStop && window.__lbStop()", null);
        clearBrowserInternal(false);
        status.setText("Clearing browser data...");
    }

    private void onStartPressed() {
        autoMode = true;
        autoJobId = -1;
        autoNational = "";
        lastOtpKey = "";
        lastCredsKey = "";
        finishedKey = "";
        pendingNumber = null;
        status.setText("Starting backend...");
        new Thread(() -> {
            String cfg = httpRequest("GET", CONFIG_URL + "?t=" + System.currentTimeMillis(), null);
            if (cfg != null) {
                try {
                    String b = new JSONObject(cfg).optString("backend_url", "");
                    if (!b.isEmpty()) {
                        backendUrl = b.replaceAll("/+$", "");
                        getSharedPreferences("linebet", MODE_PRIVATE).edit().putString("backend_url", backendUrl).apply();
                    }
                } catch (Exception ignored) {
                }
            }
            String res = httpRequest("POST", backendUrl + "/api/start", "{}");
            runOnUiThread(() -> {
                if (!autoMode) return;
                if (res == null) {
                    status.setText("Backend not reachable: " + backendUrl);
                    autoMode = false;
                    return;
                }
                status.setText("Started. Waiting for number...");
                startPolling();
            });
        }).start();
    }

    private void onStopPressed() {
        autoMode = false;
        pendingNumber = null;
        main.removeCallbacks(pollTick);
        web.evaluateJavascript("window.__lbStop && window.__lbStop()", null);
        status.setText("Stopped");
        new Thread(() -> httpRequest("POST", backendUrl + "/api/stop", "{}")).start();
    }

    private final Runnable pollTick = new Runnable() {
        @Override
        public void run() {
            if (!autoMode) return;
            if (pollBusy) {
                main.postDelayed(this, 900);
                return;
            }
            pollBusy = true;
            new Thread(() -> {
                String res = httpRequest("GET", backendUrl + "/api/job", null);
                runOnUiThread(() -> {
                    pollBusy = false;
                    if (autoMode && res != null) handleJob(res);
                });
            }).start();
            main.postDelayed(this, 1100);
        }
    };

    private void startPolling() {
        main.removeCallbacks(pollTick);
        main.postDelayed(pollTick, 300);
    }

    private void postStageAsync(int id, String stage, String error) {
        new Thread(() -> {
            try {
                JSONObject o = new JSONObject();
                o.put("id", id);
                o.put("stage", stage);
                if (error != null && !error.isEmpty()) o.put("error", error);
                httpRequest("POST", backendUrl + "/api/status", o.toString());
            } catch (Exception ignored) {
            }
        }).start();
    }

    private void handleJob(String res) {
        try {
            JSONObject root = new JSONObject(res);
            if (!root.optBoolean("running", false)) return;
            JSONObject job = root.optJSONObject("job");
            if (job == null) return;
            int id = job.optInt("id", -1);
            String national = job.optString("national", "");
            String st = job.optString("status", "");
            if (id < 0 || national.isEmpty()) return;

            if (id != autoJobId) {
                autoJobId = id;
                autoNational = national;
                lastOtpKey = "";
                lastCredsKey = "";
                finishedKey = "";
                phone.setText(national);
                status.setText("New number " + national + " - loading...");
                pendingNumber = national;
                clearBrowserInternal(true);
                return;
            }

            if ("otp_received".equals(st)) {
                String otp = job.optString("otp", "");
                String key = id + ":" + otp;
                if (!otp.isEmpty() && !key.equals(lastOtpKey)) {
                    lastOtpKey = key;
                    status.setText("OTP " + otp + " received - typing...");
                    String js = "window.__lbSubmitOtp && window.__lbSubmitOtp('" + otp + "')";
                    web.evaluateJavascript(js, null);
                }
            } else if ("waiting_creds".equals(st) || "otp_submitted".equals(st)) {
                status.setText("OTP submitted - waiting for second SMS");
            } else if ("waiting_otp".equals(st) || "sms_sent".equals(st)) {
                status.setText("SMS sent - waiting OTP for " + autoNational);
            } else if ("number_ready".equals(st)) {
                status.setText("Starting " + autoNational + "...");
            } else if ("creds_received".equals(st)) {
                JSONObject creds = job.optJSONObject("creds");
                String raw = creds != null ? creds.optString("raw", "") : "";
                String user = creds != null ? creds.optString("username", "") : "";
                String pass = creds != null ? creds.optString("password", "") : "";
                String key = id + ":" + raw + ":" + user + ":" + pass;
                if (!key.equals(lastCredsKey)) {
                    lastCredsKey = key;
                    String show = pass.isEmpty() ? raw : (user + " / " + pass);
                    status.setText("Registered! " + show);
                    try {
                        ClipboardManager cb = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                        cb.setPrimaryClip(ClipData.newPlainText("LineBet account", show));
                    } catch (Exception ignored) {
                    }
                    postStageAsync(id, "done", "");
                    clearBrowserInternal(false);
                }
            } else if ("timeout".equals(st) || "failed".equals(st)) {
                String key = id + ":" + st;
                if (!key.equals(finishedKey)) {
                    finishedKey = key;
                    String err = job.optString("error", st);
                    status.setText("Job ended: " + err + " - next number...");
                    postStageAsync(id, "failed", err);
                    clearBrowserInternal(false);
                }
            }
        } catch (Exception ignored) {
        }
    }

    private void onSolverEvent(String type, String data) {
        if (!autoMode) return;
        if ("sms_sent".equals(type)) {
            status.setText("SMS sent - waiting OTP");
            if (autoJobId > 0) postStageAsync(autoJobId, "sms_sent", "");
        } else if ("send_failed".equals(type)) {
            status.setText("Send failed: " + data);
            if (autoJobId > 0) postStageAsync(autoJobId, "send_failed", data);
        } else if ("otp_submitted".equals(type)) {
            status.setText("OTP submitted - waiting for second SMS");
            if (autoJobId > 0) postStageAsync(autoJobId, "otp_submitted", "");
        } else if ("otp_failed".equals(type)) {
            status.setText("OTP submit error: " + data);
            if (autoJobId > 0) postStageAsync(autoJobId, "send_failed", data);
        }
    }

    private void clearBrowserInternal(boolean loadAfter) {
        String js = "(function(){try{localStorage.clear();sessionStorage.clear();}catch(e){}" +
                "try{if(indexedDB&&indexedDB.databases){indexedDB.databases().then(function(ds){ds.forEach(function(d){try{indexedDB.deleteDatabase(d.name)}catch(e){}})})}}catch(e){}" +
                "try{if(window.caches){caches.keys().then(function(ks){ks.forEach(function(k){try{caches.delete(k)}catch(e){}})})}}catch(e){}" +
                "try{if(navigator.serviceWorker&&navigator.serviceWorker.getRegistrations){navigator.serviceWorker.getRegistrations().then(function(rs){rs.forEach(function(r){try{r.unregister()}catch(e){}})})}}catch(e){}" +
                "return 'ok';})()";
        try {
            if (web.getUrl() != null && !web.getUrl().equals("about:blank")) {
                web.evaluateJavascript(js, null);
            }
        } catch (Exception ignored) {
        }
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
                if (loadAfter) {
                    main.postDelayed(() -> web.loadUrl(URL), 450);
                }
            } catch (Exception e) {
                status.setText("Clear failed: " + e.getMessage());
            }
        }, 500);
    }

    @Override
    public void onBackPressed() {
        String u = web != null ? web.getUrl() : null;
        if (web != null && web.canGoBack() && u != null && !u.equals("about:blank")) web.goBack();
        else super.onBackPressed();
    }
}
