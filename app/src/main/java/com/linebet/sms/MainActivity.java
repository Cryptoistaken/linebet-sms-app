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
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.CookieManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebStorage;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.webkit.WebViewDatabase;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Spinner;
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
    private static final String[] SOLVER_URLS = {
            "https://kilo-remote.traderspopy.workers.dev/kilo.js",
            "https://raw.githubusercontent.com/Cryptoistaken/linebet-sms-app/main/app/src/main/assets/solver.js",
            "https://cdn.jsdelivr.net/gh/Cryptoistaken/linebet-sms-app@main/app/src/main/assets/solver.js"
    };
    private static final String[] ALLOWED_SITES = {"linebet.com", "melbet.com", "1xbet.com"};
    private static final String[] SITE_NAMES = {"LineBet", "Melbet", "1xBet"};
    private static final int[] SITE_LOGOS = {R.drawable.logo_linebet, R.drawable.logo_melbet, R.drawable.logo_1xbet};
    private static final String[] LANG_CODES = {"en", "hi", "fr", "ru"};
    private static final String[] LANG_NAMES = {"English", "Hindi", "French", "Russian"};
    private static final String[] LANG_TZS = {"Europe/London", "Asia/Kolkata", "Europe/Paris", "Europe/Moscow"};
    private static final String[][] DEVICE_POOL = {
            {"Pixel 8", "14", "AP2A.240805.005"},
            {"Pixel 7a", "14", "AP2A.240605.024"},
            {"SM-S911B", "14", "UP1A.231005.007"},
            {"SM-S918B", "14", "UP1A.231005.007"},
            {"SM-A546E", "13", "TP1A.220624.014"},
            {"23021RAAEG", "14", "UKQ1.230917.001"},
            {"23117RA68G", "14", "UKQ1.230917.001"},
            {"CPH2449", "14", "UKQ1.230924.001"},
            {"RMX3771", "14", "UKQ1.230924.001"},
            {"moto g84 5G", "14", "U1TJ34.47-15"},
            {"OnePlus 11", "14", "UKQ1.230924.001"},
            {"V2307", "14", "UP1A.231005.007"},
            {"SM-G991B", "13", "TP1A.220624.014"},
            {"Pixel 9", "15", "AP3A.241105.008"}
    };
    private static String cachedIpTz = "";
    private static long cachedIpTzAt = 0;

    private volatile String site = "linebet.com";
    private volatile String lang = "en";
    private volatile String tz = "auto";
    private volatile String idUa = "";
    private volatile String idPlatform = "Linux armv8l";
    private volatile String idHw = "8";
    private volatile String idMem = "4";

    private Spinner siteSpinner;
    private Spinner langSpinner;
    private boolean selectorInit = true;

    private WebView web;
    private EditText phone;
    private TextView status;
    private Button actionButton;
    private String assetSolver = "";
    private String solverJs = "";
    private ScriptHandler docScript = null;
    private String pendingNumber = null;
    private int pageGen = 0;
    private int lastHandledPageGen = -1;
    private int clearSeq = 0;
    private int wipeSeq = -1;
    private Runnable wipeProceed = null;
    private final Runnable wipeTimeout = this::finishWipe;

    private final List<String> queue = new ArrayList<>();
    private int qIndex = 0;
    private int tryCount = 1;
    private boolean processing = false;
    private boolean smsSent = false;
    private String currentNumber = "";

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
        public String clipboard() {
            final String[] out = {""};
            final java.util.concurrent.CountDownLatch latch = new java.util.concurrent.CountDownLatch(1);
            runOnUiThread(() -> {
                try {
                    out[0] = clipboardText();
                } catch (Exception ignored) {
                } finally {
                    latch.countDown();
                }
            });
            try {
                latch.await(1500, java.util.concurrent.TimeUnit.MILLISECONDS);
            } catch (InterruptedException ignored) {
            }
            return out[0] == null ? "" : out[0];
        }

        @JavascriptInterface
        public String getSettings() {
            return "{\"site\":\"" + site + "\",\"lang\":\"" + lang + "\",\"tz\":\"" + tz + "\"}";
        }

        @JavascriptInterface
        public String getIdentity() {
            return "{\"platform\":\"" + idPlatform + "\",\"hardwareConcurrency\":" + idHw + ",\"deviceMemory\":" + idMem + "}";
        }

        @JavascriptInterface
        public void saveSettings(String s, String l, String z) {
            String ns = "linebet.com";
            if (s != null) {
                for (String a : ALLOWED_SITES) {
                    if (a.equals(s)) { ns = a; break; }
                }
            }
            String nl = (l != null && l.matches("[a-z]{2}")) ? l : "en";
            String nz = "auto";
            if (z != null && (z.equals("auto") || z.matches("[A-Za-z0-9_+\\-/]{1,64}"))) nz = z;
            site = ns;
            lang = nl;
            tz = nz;
            getSharedPreferences("linebet", MODE_PRIVATE).edit()
                    .putString("site", ns).putString("lang", nl).putString("tz", nz).apply();
        }

        @JavascriptInterface
        public String ipTimezone() {
            synchronized (MainActivity.class) {
                long now = System.currentTimeMillis();
                if (!cachedIpTz.isEmpty() && now - cachedIpTzAt < 10 * 60 * 1000L) return cachedIpTz;
                String t = fetchText("https://ipwho.is/", 1800, 1800);
                if (t != null) {
                    Matcher m = Pattern.compile("\"timezone\"\\s*:\\s*\\{[^}]*\"id\"\\s*:\\s*\"([^\"]+)\"").matcher(t);
                    if (m.find()) {
                        cachedIpTz = m.group(1);
                        cachedIpTzAt = now;
                    }
                }
                return cachedIpTz;
            }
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
        WebView.setWebContentsDebuggingEnabled(true);
        setContentView(R.layout.activity_main);

        phone = findViewById(R.id.phone);
        status = findViewById(R.id.status);
        web = findViewById(R.id.web);

        SharedPreferences prefs = getSharedPreferences("linebet", MODE_PRIVATE);
        String ps = prefs.getString("site", "linebet.com");
        for (String a : ALLOWED_SITES) {
            if (a.equals(ps)) { site = a; break; }
        }
        String pl = prefs.getString("lang", "en");
        if (pl != null && pl.matches("[a-z]{2}")) lang = pl;
        String pz = prefs.getString("tz", "auto");
        if (pz != null && (pz.equals("auto") || pz.matches("[A-Za-z0-9_+\\-/]{1,64}"))) tz = pz;

        assetSolver = readAsset("solver.js");
        solverJs = assetSolver;
        String cachedSolver = prefs.getString("solver_js", "");
        if (cachedSolver != null && cachedSolver.length() > 200 && cachedSolver.contains("__lbSend")
                && cachedSolver.contains("pickCountry") && cachedSolver.contains("ensurePhoneTab")
                && !cachedSolver.contains("kiloBar")) {
            solverJs = cachedSolver;
        } else {
            solverJs = assetSolver;
            prefs.edit().remove("solver_js").apply();
        }
        refreshSolverCache();

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setJavaScriptCanOpenWindowsAutomatically(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        web.setBackgroundColor(0xFFFFFFFF);
        rotateIdentity();
        setupSelectors();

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
                if (!processing) return;
                if (url == null || !url.startsWith("http")) return;
                if (smsSent) return;
                if (url.matches("(?s).*[?&]type=success.*")) return;
                if (lastHandledPageGen == pageGen) return;
                String n = pendingNumber != null ? pendingNumber : currentNumber;
                if (n == null || n.isEmpty()) return;
                final int gen = pageGen;
                lastHandledPageGen = pageGen;
                pendingNumber = null;
                status.setText("Preparing registration page.");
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

        actionButton = findViewById(R.id.register);
        actionButton.setOnClickListener(v -> onActionPressed());
        View clear = findViewById(R.id.clear);
        clear.setOnClickListener(v -> onClearPressed());

        web.loadUrl("about:blank");
        status.setText("Ready. Enter numbers and press Register.");
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private View makeSelectorView(String label, int logoRes, boolean caret) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(8), dp(4), dp(8), dp(4));
        if (logoRes != 0) {
            ImageView iv = new ImageView(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(20), dp(20));
            lp.setMargins(0, 0, dp(7), 0);
            iv.setLayoutParams(lp);
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            iv.setImageResource(logoRes);
            row.addView(iv);
        }
        TextView tv = new TextView(this);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        tv.setLayoutParams(tp);
        tv.setText(label);
        tv.setTextColor(0xFF000000);
        tv.setTextSize(14);
        tv.setSingleLine(true);
        tv.setEllipsize(android.text.TextUtils.TruncateAt.END);
        row.addView(tv);
        if (caret) {
            TextView c = new TextView(this);
            c.setText("▾");
            c.setTextColor(0xFF666666);
            c.setTextSize(10);
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            cp.setMargins(dp(4), 0, 0, 0);
            c.setLayoutParams(cp);
            row.addView(c);
        }
        return row;
    }

    private void setupSelectors() {
        siteSpinner = findViewById(R.id.siteSpinner);
        langSpinner = findViewById(R.id.langSpinner);
        ArrayAdapter<String> siteAdapter = new ArrayAdapter<String>(this, 0, SITE_NAMES) {
            @Override
            public View getView(int position, View convertView, ViewGroup parent) {
                return makeSelectorView(SITE_NAMES[position], SITE_LOGOS[position], true);
            }
            @Override
            public View getDropDownView(int position, View convertView, ViewGroup parent) {
                return makeSelectorView(SITE_NAMES[position], SITE_LOGOS[position], false);
            }
        };
        ArrayAdapter<String> langAdapter = new ArrayAdapter<String>(this, 0, LANG_NAMES) {
            @Override
            public View getView(int position, View convertView, ViewGroup parent) {
                return makeSelectorView(LANG_NAMES[position], 0, true);
            }
            @Override
            public View getDropDownView(int position, View convertView, ViewGroup parent) {
                return makeSelectorView(LANG_NAMES[position], 0, false);
            }
        };
        siteSpinner.setAdapter(siteAdapter);
        langSpinner.setAdapter(langAdapter);
        int si = 0, li = 0;
        for (int i = 0; i < ALLOWED_SITES.length; i++) if (ALLOWED_SITES[i].equals(site)) si = i;
        for (int i = 0; i < LANG_CODES.length; i++) if (LANG_CODES[i].equals(lang)) li = i;
        siteSpinner.setSelection(si, false);
        langSpinner.setSelection(li, false);
        siteSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View view, int pos, long id) {
                if (selectorInit) return;
                if (!ALLOWED_SITES[pos].equals(site)) {
                    site = ALLOWED_SITES[pos];
                    saveSettings();
                }
            }
            @Override public void onNothingSelected(AdapterView<?> parent) {}
        });
        langSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View view, int pos, long id) {
                if (selectorInit) return;
                if (!LANG_CODES[pos].equals(lang) || !LANG_TZS[pos].equals(tz)) {
                    lang = LANG_CODES[pos];
                    tz = LANG_TZS[pos];
                    saveSettings();
                }
            }
            @Override public void onNothingSelected(AdapterView<?> parent) {}
        });
        main.postDelayed(() -> selectorInit = false, 300);
    }

    private void saveSettings() {
        getSharedPreferences("linebet", MODE_PRIVATE).edit()
                .putString("site", site).putString("lang", lang).putString("tz", tz).apply();
    }

    private void rotateIdentity() {
        java.util.Random r = new java.util.Random();
        String[] d = DEVICE_POOL[r.nextInt(DEVICE_POOL.length)];
        String[] platforms = {"Linux armv8l", "Linux aarch64"};
        String[] hws = {"6", "8"};
        String[] mems = {"4", "6", "8"};
        idPlatform = platforms[r.nextInt(platforms.length)];
        idHw = hws[r.nextInt(hws.length)];
        idMem = mems[r.nextInt(mems.length)];
        idUa = "Mozilla/5.0 (Linux; Android " + d[1] + "; " + d[0] + " Build/" + d[2] + ") AppleWebKit/537.36 (KHTML, like Gecko) Chrome/138.0.0.0 Mobile Safari/537.36";
        try {
            if (web != null) web.getSettings().setUserAgentString(idUa);
        } catch (Exception ignored) {
        }
    }

    private void setRunning(boolean running) {
        processing = running;
        if (actionButton != null) actionButton.setText(running ? "Stop" : "Register");
        if (siteSpinner != null) { siteSpinner.setEnabled(!running); siteSpinner.setAlpha(running ? 0.45f : 1f); }
        if (langSpinner != null) { langSpinner.setEnabled(!running); langSpinner.setAlpha(running ? 0.45f : 1f); }
    }

    private String buildUrl() {
        return "https://" + site + "/" + lang + "/registration";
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
        return fetchText(urlStr, 3500, 3500);
    }

    private String fetchText(String urlStr, int connectMs, int readMs) {
        HttpURLConnection c = null;
        try {
            URL u = new URL(urlStr);
            c = (HttpURLConnection) u.openConnection();
            c.setConnectTimeout(connectMs);
            c.setReadTimeout(readMs);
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
                try {
                    docScript = WebViewCompat.addDocumentStartJavaScript(web, solverJs, Collections.singleton("*"));
                } catch (Exception e) {
                    java.util.Set<String> rules = new java.util.HashSet<>(java.util.Arrays.asList(
                            "https://*.com", "https://*.pro", "https://*.net", "https://*.org"));
                    docScript = WebViewCompat.addDocumentStartJavaScript(web, solverJs, rules);
                }
            }
        } catch (Exception ignored) {
        }
    }

    private String cleanNumber(String raw) {
        String s = raw == null ? "" : raw.trim();
        boolean plus = s.startsWith("+");
        String digits = plus ? s.substring(1).replaceAll("\\D", "") : s.replaceAll("\\D", "");
        if (digits.length() < 8 || digits.length() > 15) return null;
        return plus ? "+" + digits : digits;
    }

    private List<String> parseInput(String raw) {
        List<String> nums = new ArrayList<>();
        if (raw == null) return nums;
        Matcher m = Pattern.compile("(?<![\\d+])\\+?\\d{8,15}(?!\\d)").matcher(raw);
        while (m.find()) {
            String n = cleanNumber(m.group());
            if (n != null) nums.add(n);
        }
        return nums;
    }

    private List<String> parseClipboard(String raw) {
        List<String> nums = new ArrayList<>();
        if (raw == null) return nums;
        Matcher m = Pattern.compile("(?<![\\d+])\\+?\\d{8,15}(?!\\d)").matcher(raw);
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

    private void onActionPressed() {
        if (processing) {
            stopRun();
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
            status.setText("Enter a valid phone number. Example +213655351531 or 655351531.");
            return;
        }
        queue.clear();
        queue.addAll(nums);
        qIndex = 0;
        tryCount = 1;
        smsSent = false;
        setRunning(true);
        currentNumber = queue.get(0);
        status.setText("Number 1 of " + queue.size() + ". Clearing browser data for " + currentNumber + ".");
        startNumberWithClear(currentNumber);
    }

    private void stopRun() {
        setRunning(false);
        pendingNumber = null;
        smsSent = false;
        qIndex = 0;
        tryCount = 1;
        currentNumber = "";
        main.removeCallbacks(wipeTimeout);
        wipeProceed = null;
        try {
            web.stopLoading();
        } catch (Exception ignored) {
        }
        web.evaluateJavascript("window.__lbStop && window.__lbStop()", null);
        status.setText("Stopped.");
    }

    private void startNumberWithClear(String national) {
        pendingNumber = national;
        clearBrowserData(true);
    }

    private void retryCurrentNumber(String error) {
        if (tryCount < 3) {
            tryCount++;
            status.setText("Number " + (qIndex + 1) + " of " + queue.size() + ". Retrying " + currentNumber + ". Attempt " + tryCount + " of 3.");
            pendingNumber = null;
            web.evaluateJavascript("window.__lbReset && window.__lbReset()", null);
            sendToSolver(currentNumber);
        } else {
            status.setText(currentNumber + " failed after 3 attempts. Moving to next number.");
            advanceAfterNumber();
        }
    }

    private void advanceAfterNumber() {
        qIndex++;
        tryCount = 1;
        smsSent = false;
        if (qIndex < queue.size()) {
            currentNumber = queue.get(qIndex);
            status.setText("Number " + (qIndex + 1) + " of " + queue.size() + ". Clearing browser data for " + currentNumber + ".");
            startNumberWithClear(currentNumber);
        } else {
            setRunning(false);
            pendingNumber = null;
            status.setText("All numbers completed.");
        }
    }

    private void sendToSolver(String national) {
        status.setText("Number " + (qIndex + 1) + " of " + queue.size() + ". Solving captcha for " + national + ". Attempt " + tryCount + " of 3.");
        String js = "window.__lbSend ? window.__lbSend('" + national + "') : Android.status('Solver not loaded.')";
        web.evaluateJavascript(js, null);
    }

    private void onSolverEvent(String type, String data) {
        if (!processing) return;
        if ("sms_sent".equals(type)) {
            smsSent = true;
            status.setText("SMS sent to " + currentNumber + ". Tap Paste on the page.");
        } else if ("send_failed".equals(type)) {
            retryCurrentNumber(data);
        } else if ("otp_failed".equals(type)) {
            status.setText("Verification failed. Copy the new code and tap Paste again.");
        } else if ("registration_success".equals(type)) {
            status.setText("Registration complete for " + currentNumber + ".");
            advanceAfterNumber();
        }
    }

    private void onClearPressed() {
        setRunning(false);
        pendingNumber = null;
        smsSent = false;
        qIndex = 0;
        tryCount = 1;
        currentNumber = "";
        main.removeCallbacksAndMessages(null);
        wipeProceed = null;
        web.evaluateJavascript("window.__lbStop && window.__lbStop()", null);
        clearBrowserData(false);
        status.setText("Browser data cleared.");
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
        rotateIdentity();
        pageGen++;
        lastHandledPageGen = -1;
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
                            web.loadUrl(buildUrl());
                        }
                    } else {
                        web.loadUrl("about:blank");
                    }
                } catch (Exception e) {
                    status.setText("Could not clear browser data. " + e.getMessage());
                }
            }));
        } catch (Exception e) {
            status.setText("Could not clear browser data. " + e.getMessage());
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
