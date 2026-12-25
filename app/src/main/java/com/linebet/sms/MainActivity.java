package com.linebet.sms;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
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

import androidx.webkit.ScriptHandler;
import androidx.webkit.WebViewCompat;
import androidx.webkit.WebViewFeature;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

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
    private ScriptHandler docScript = null;
    private String pendingNumber = null;
    private int pageGen = 0;
    private int clearSeq = 0;
    private int wipeSeq = -1;
    private Runnable wipeProceed = null;
    private final Runnable wipeTimeout = this::finishWipe;

    private final List<String> queue = new ArrayList<>();
    private int qIndex = 0;
    private int tryCount = 1;
    private boolean processing = false;
    private String currentNumber = "";

    private AlertDialog otpDialog;
    private TextView otpMessage;
    private EditText otpInput;
    private TextView otpError;
    private boolean otpSubmitting = false;

    private final Handler main = new Handler(Looper.getMainLooper());

    class Bridge {
        @JavascriptInterface
        public void status(String msg) {
            runOnUiThread(() -> {
                if (processing) status.setText(msg == null ? "" : msg);
            });
        }

        @JavascriptInterface
        public void event(String type, String data) {
            runOnUiThread(() -> onSolverEvent(type == null ? "" : type, data == null ? "" : data));
        }

        @JavascriptInterface
        public void wipeDone(String seq) {
            runOnUiThread(() -> {
                try {
                    if (wipeSeq == Integer.parseInt(seq)) finishWipe();
                } catch (Exception ignored) {
                }
            });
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
        solverJs = assetSolver;
        refreshSolverCache();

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
                pageGen++;
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                if (!processing || pendingNumber == null) return;
                if (url == null || !url.contains("linebet.com")) return;
                final int gen = pageGen;
                final String n = pendingNumber;
                pendingNumber = null;
                status.setText("Loading solver...");
                web.evaluateJavascript("typeof window.__lbSend === 'function'", res -> {
                    if (gen != pageGen || !processing) return;
                    if ("true".equals(res)) {
                        sendToSolver(n);
                    } else {
                        web.evaluateJavascript(solverJs, r -> {
                            if (gen == pageGen && processing) sendToSolver(n);
                        });
                    }
                });
                refreshSolverCache();
            }
        });

        Button register = findViewById(R.id.register);
        register.setOnClickListener(v -> onRegisterPressed());
        View clear = findViewById(R.id.clear);
        clear.setOnClickListener(v -> onClearPressed());

        web.loadUrl("about:blank");
        status.setText("Ready. Enter number(s) and press Register.");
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
            c.setConnectTimeout(3500);
            c.setReadTimeout(3500);
            c.setInstanceFollowRedirects(true);
            c.setRequestProperty("Cache-Control", "no-cache");
            c.setRequestProperty("User-Agent", "KiloApp/1.0");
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

    private void refreshSolverCache() {
        new Thread(() -> {
            String remote = null;
            for (String u : SOLVER_URLS) {
                String t = fetchText(u + "?t=" + System.currentTimeMillis() + Math.random());
                if (t != null && t.length() > 200 && t.contains("__lbSend")) {
                    remote = t;
                    break;
                }
            }
            final String got = remote;
            if (got == null) return;
            runOnUiThread(() -> {
                solverJs = got;
                getSharedPreferences("linebet", MODE_PRIVATE).edit().putString("solver_js", got).apply();
                registerDocStart();
            });
        }).start();
    }

    private void registerDocStart() {
        try {
            if (docScript != null) {
                try { docScript.remove(); } catch (Exception ignored) {}
                docScript = null;
            }
            if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
                docScript = WebViewCompat.addDocumentStartJavaScript(web, solverJs, Collections.singleton("https://linebet.com"));
            }
        } catch (Exception ignored) {
        }
    }

    private String cleanNumber(String raw) {
        String digits = raw == null ? "" : raw.replaceAll("\\D", "");
        if (digits.startsWith("213")) digits = digits.substring(3);
        if (digits.startsWith("0")) digits = digits.substring(1);
        if (digits.length() < 8 || digits.length() > 10) return null;
        return digits;
    }

    private List<String> parseInput(String raw) {
        List<String> nums = new ArrayList<>();
        String[] parts = raw == null ? new String[0] : raw.trim().split("[\\s,;]+");
        for (String p : parts) {
            if (p.isEmpty()) continue;
            String n = cleanNumber(p);
            if (n != null) nums.add(n);
        }
        return nums;
    }

    private List<String> parseClipboard(String raw) {
        List<String> nums = new ArrayList<>();
        if (raw == null) return nums;
        Matcher m = Pattern.compile("(?<!\\d)\\d{8,12}(?!\\d)").matcher(raw);
        while (m.find()) {
            String n = cleanNumber(m.group());
            if (n != null) nums.add(n);
        }
        return nums;
    }

    private String clipboardText() {
        try {
            ClipboardManager cb = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (cb == null || !cb.hasPrimaryClip()) return "";
            ClipData cd = cb.getPrimaryClip();
            if (cd == null) return "";
            StringBuilder all = new StringBuilder();
            for (int i = 0; i < cd.getItemCount(); i++) {
                CharSequence t = cd.getItemAt(i).coerceToText(this);
                if (t != null) all.append(t).append(' ');
            }
            return all.toString();
        } catch (Exception e) {
            return "";
        }
    }

    private void onRegisterPressed() {
        if (processing) {
            status.setText("Already running...");
            return;
        }
        String raw = phone.getText() == null ? "" : phone.getText().toString();
        List<String> nums = parseInput(raw);
        if (nums.isEmpty()) {
            nums = parseClipboard(clipboardText());
            if (!nums.isEmpty()) {
                StringBuilder sb = new StringBuilder();
                for (String n : nums) {
                    if (sb.length() > 0) sb.append(' ');
                    sb.append(n);
                }
                phone.setText(sb.toString());
            }
        }
        if (nums.isEmpty()) {
            status.setText("Enter at least one valid phone number");
            return;
        }
        queue.clear();
        queue.addAll(nums);
        qIndex = 0;
        tryCount = 1;
        processing = true;
        currentNumber = queue.get(0);
        status.setText("(" + (qIndex + 1) + "/" + queue.size() + ") " + currentNumber + " — clearing browser...");
        startNumberWithClear(currentNumber);
    }

    private void startNumberWithClear(String national) {
        pendingNumber = national;
        clearBrowserData(true);
    }

    private void retryCurrentNumber(String error) {
        if (tryCount < 3) {
            tryCount++;
            status.setText("(" + (qIndex + 1) + "/" + queue.size() + ") " + currentNumber + " — retry " + tryCount + "/3...");
            pendingNumber = currentNumber;
            pageGen++;
            web.stopLoading();
            web.loadUrl(URL);
        } else {
            status.setText(currentNumber + " failed after 3 attempts (" + error + ") — next");
            advanceAfterNumber();
        }
    }

    private void advanceAfterNumber() {
        dismissOtpDialog();
        qIndex++;
        tryCount = 1;
        if (qIndex < queue.size()) {
            currentNumber = queue.get(qIndex);
            status.setText("(" + (qIndex + 1) + "/" + queue.size() + ") " + currentNumber + " — clearing browser...");
            startNumberWithClear(currentNumber);
        } else {
            processing = false;
            pendingNumber = null;
            status.setText("All done ✅");
        }
    }

    private void sendToSolver(String national) {
        status.setText("(" + (qIndex + 1) + "/" + queue.size() + ") " + national + " — solving captcha " + tryCount + "/3...");
        String js = "window.__lbSend ? window.__lbSend('" + national + "') : Android.status('Solver not loaded')";
        web.evaluateJavascript(js, null);
    }

    private void onSolverEvent(String type, String data) {
        if (!processing) return;
        if ("sms_sent".equals(type)) {
            status.setText("SMS sent to " + currentNumber + " — enter OTP");
            showOtpDialog(null);
        } else if ("send_failed".equals(type)) {
            retryCurrentNumber(data);
        } else if ("otp_failed".equals(type)) {
            otpSubmitting = false;
            status.setText("OTP not accepted — try again");
            showOtpDialog(data.isEmpty() ? "OTP not accepted" : data);
        } else if ("registration_success".equals(type)) {
            otpSubmitting = false;
            dismissOtpDialog();
            status.setText("Done ✅ " + currentNumber);
            advanceAfterNumber();
        }
    }

    private void ensureOtpDialog() {
        if (otpDialog != null) return;
        View view = LayoutInflater.from(this).inflate(R.layout.dialog_otp, null);
        otpMessage = view.findViewById(R.id.otpMessage);
        otpInput = view.findViewById(R.id.otpInput);
        otpError = view.findViewById(R.id.otpError);
        Button paste = view.findViewById(R.id.otpPaste);
        Button cancel = view.findViewById(R.id.otpCancel);

        otpInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                String v = s == null ? "" : s.toString();
                if (v.length() == 5 && !otpSubmitting) submitOtpFromDialog();
            }
        });

        paste.setOnClickListener(v -> {
            try {
                String raw = clipboardText();
                String digits = "";
                Matcher m = Pattern.compile("(\\d{5})").matcher(raw == null ? "" : raw);
                if (m.find()) digits = m.group(1);
                else {
                    digits = (raw == null ? "" : raw).replaceAll("\\D", "");
                    if (digits.length() > 5) digits = digits.substring(0, 5);
                }
                otpInput.setText(digits);
                otpInput.setSelection(otpInput.getText().length());
            } catch (Exception ignored) {
            }
        });
        cancel.setOnClickListener(v -> {
            dismissOtpDialog();
            processing = false;
            pendingNumber = null;
            web.evaluateJavascript("window.__lbStop && window.__lbStop()", null);
            status.setText("Cancelled");
        });

        otpDialog = new AlertDialog.Builder(this).setView(view).setCancelable(false).create();
    }

    private void showOtpDialog(String error) {
        if (!processing) return;
        ensureOtpDialog();
        boolean hasError = error != null && !error.isEmpty();
        if (otpDialog.isShowing() && !hasError) return;
        otpMessage.setText("5-digit code sent to " + currentNumber);
        if (hasError) {
            otpError.setText(error);
            otpError.setVisibility(View.VISIBLE);
        } else {
            otpError.setText("");
            otpError.setVisibility(View.GONE);
        }
        otpInput.setText("");
        if (!otpDialog.isShowing()) otpDialog.show();
        otpInput.requestFocus();
    }

    private void submitOtpFromDialog() {
        if (otpSubmitting || !processing || otpInput == null) return;
        String otp = otpInput.getText() == null ? "" : otpInput.getText().toString().replaceAll("\\D", "");
        if (otp.length() != 5) {
            otpError.setText("Enter the 5-digit OTP");
            otpError.setVisibility(View.VISIBLE);
            return;
        }
        otpSubmitting = true;
        dismissOtpDialog();
        status.setText("Submitting OTP for " + currentNumber + "...");
        String js = "window.__lbSubmitOtp && window.__lbSubmitOtp('" + otp + "')";
        web.evaluateJavascript(js, null);
    }

    private void dismissOtpDialog() {
        try {
            if (otpDialog != null && otpDialog.isShowing()) otpDialog.dismiss();
        } catch (Exception ignored) {
        }
    }

    private void onClearPressed() {
        processing = false;
        pendingNumber = null;
        qIndex = 0;
        tryCount = 1;
        currentNumber = "";
        otpSubmitting = false;
        dismissOtpDialog();
        main.removeCallbacksAndMessages(null);
        wipeProceed = null;
        web.evaluateJavascript("window.__lbStop && window.__lbStop()", null);
        clearBrowserData(false);
        status.setText("Browser data cleared");
    }

    private void finishWipe() {
        if (wipeProceed == null) return;
        Runnable r = wipeProceed;
        wipeProceed = null;
        wipeSeq = -1;
        main.removeCallbacks(wipeTimeout);
        r.run();
    }

    private void clearBrowserData(boolean loadAfter) {
        final int seq = ++clearSeq;
        pageGen++;
        wipeProceed = null;
        wipeSeq = -1;
        main.removeCallbacks(wipeTimeout);
        try {
            web.stopLoading();
        } catch (Exception ignored) {
        }
        String current = null;
        try {
            current = web.getUrl();
        } catch (Exception ignored) {
        }
        if (current == null || current.equals("about:blank")) {
            nativeClear(seq, loadAfter);
            return;
        }
        wipeSeq = seq;
        wipeProceed = () -> nativeClear(seq, loadAfter);
        main.postDelayed(wipeTimeout, 600);
        String js = "(function(){try{localStorage.clear();sessionStorage.clear();}catch(e){}" +
                "var ps=[];" +
                "try{if(indexedDB&&indexedDB.databases){ps.push(indexedDB.databases().then(function(ds){return Promise.all(ds.map(function(d){return new Promise(function(r){try{var q=indexedDB.deleteDatabase(d.name);q.onsuccess=q.onerror=q.onblocked=function(){r()};}catch(e){r()}})}))}))}}catch(e){}" +
                "try{if(window.caches){ps.push(caches.keys().then(function(ks){return Promise.all(ks.map(function(k){return caches.delete(k)}))}))}}catch(e){}" +
                "try{if(navigator.serviceWorker&&navigator.serviceWorker.getRegistrations){ps.push(navigator.serviceWorker.getRegistrations().then(function(rs){return Promise.all(rs.map(function(reg){return reg.unregister()}))}))}}catch(e){}" +
                "Promise.all(ps.map(function(p){return Promise.resolve(p).catch(function(){});})).then(function(){try{Android.wipeDone('" + seq + "')}catch(e){}});" +
                "})()";
        try {
            web.evaluateJavascript(js, null);
        } catch (Exception ignored) {
        }
    }

    private void nativeClear(final int seq, final boolean loadAfter) {
        if (seq != clearSeq) return;
        wipeSeq = -1;
        try {
            final CookieManager cm = CookieManager.getInstance();
            cm.removeAllCookies(removed -> runOnUiThread(() -> {
                if (seq != clearSeq) return;
                try {
                    cm.flush();
                    WebStorage.getInstance().deleteAllData();
                    web.clearCache(true);
                    web.clearHistory();
                    web.clearFormData();
                    web.clearSslPreferences();
                    WebViewDatabase db = WebViewDatabase.getInstance(this);
                    db.clearFormData();
                    db.clearHttpAuthUsernamePassword();
                    if (loadAfter) {
                        if (processing && pendingNumber != null) {
                            registerDocStart();
                            web.loadUrl(URL);
                        }
                    } else {
                        web.loadUrl("about:blank");
                    }
                } catch (Exception e) {
                    status.setText("Clear failed: " + e.getMessage());
                }
            }));
        } catch (Exception e) {
            status.setText("Clear failed: " + e.getMessage());
        }
    }

    @Override
    public void onBackPressed() {
        String u = web != null ? web.getUrl() : null;
        if (web != null && web.canGoBack() && u != null && !u.equals("about:blank")) web.goBack();
        else super.onBackPressed();
    }

    @Override
    protected void onDestroy() {
        main.removeCallbacksAndMessages(null);
        wipeProceed = null;
        dismissOtpDialog();
        if (web != null) {
            try {
                web.stopLoading();
                web.removeJavascriptInterface("Android");
                web.destroy();
            } catch (Exception ignored) {
            }
        }
        super.onDestroy();
    }
}
