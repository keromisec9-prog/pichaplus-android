package com.pichaplus.app;

import android.app.DownloadManager;
import android.content.Context;
import android.graphics.Color;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.net.Uri;
import android.content.Intent;
import android.os.Bundle;
import android.os.Environment;
import android.view.Gravity;
import android.view.Window;
import android.webkit.CookieManager;
import android.webkit.DownloadListener;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.ValueCallback;
import androidx.activity.result.ActivityResult;
import androidx.activity.result.ActivityResultCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.Manifest;
import android.content.pm.PackageManager;
import androidx.appcompat.app.AppCompatActivity;
import androidx.mediarouter.app.MediaRouteButton;
import com.google.android.gms.cast.framework.CastButtonFactory;
import com.google.android.gms.cast.framework.CastContext;

public class MainActivity extends AppCompatActivity {
    private ValueCallback<Uri[]> pichaFileCallback;
    static volatile String ppPickedName = "";
    static volatile String ppPickedFolder = "";
    static boolean ppAskedVideoPerm = false;
    private Intent ppPendingIntent;
    private final ActivityResultLauncher<String> ppVideoPerm = registerForActivityResult(
        new ActivityResultContracts.RequestPermission(),
        new ActivityResultCallback<Boolean>() {
            @Override public void onActivityResult(Boolean ok) {
                Intent i = ppPendingIntent;
                ppPendingIntent = null;
                if (i == null) return;
                try { pichaFilePicker.launch(i); }
                catch (Exception e) {
                    if (pichaFileCallback != null) { pichaFileCallback.onReceiveValue(null); pichaFileCallback = null; }
                }
            }
        });
    private final ActivityResultLauncher<Intent> pichaFilePicker = registerForActivityResult(
        new ActivityResultContracts.StartActivityForResult(),
        new ActivityResultCallback<ActivityResult>() {
            @Override public void onActivityResult(ActivityResult result) {
                if (pichaFileCallback == null) return;
                Uri[] r = WebChromeClient.FileChooserParams.parseResult(result.getResultCode(), result.getData());
                final ValueCallback<Uri[]> cbk = pichaFileCallback;
                if (r != null && r.length == 1 && VideoCompressor.isVideo(MainActivity.this, r[0])) {
                    ppPickedName = VideoCompressor.originalName(MainActivity.this, r[0]);
                    String why = VideoCompressor.blockReason(MainActivity.this, r[0]);
                    if (why != null) {
                        android.widget.Toast.makeText(MainActivity.this, why, android.widget.Toast.LENGTH_LONG).show();
                        cbk.onReceiveValue(null);
                    } else {
                        VideoCompressor.processWithPreview(MainActivity.this, r[0], u -> cbk.onReceiveValue(u == null ? null : new Uri[]{u}));
                    }
                } else {
                    cbk.onReceiveValue(r);
                }
                pichaFileCallback = null;
            }
        });
    private WebView webView;
    private CastContext castContext;
    private MediaRouteButton castButton;
    private volatile boolean castForcedHidden = false;
    private FrameLayout fullscreenContainer;
    private android.view.View customView;
    private WebChromeClient.CustomViewCallback customViewCallback;
    private static final String HOME_URL = "https://mypicha.uk/";

    private static boolean isPichaMain(String url) {
        if (url == null) return false;
        if (url.contains("mypicha.uk")) return true;
        try {
            String h = android.net.Uri.parse(url).getHost();
            if (h == null) return false;
            h = h.toLowerCase();
            return h.equals("mypicha.uk") || h.equals("www.mypicha.uk");
        } catch (Exception e) { return false; }
    }
    private static final String OFFLINE_URL = "file:///android_asset/offline.html";

    private boolean isConnected() {
        ConnectivityManager cm = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
        NetworkInfo info = cm.getActiveNetworkInfo();
        return info != null && info.isConnected();
    }

    public class PichaJSBridge {

        private String _shareCache = null;

        // Apps that accept shared text, priority apps first. Returns JSON:
        // [{"l":label,"p":package,"c":activityClass,"i":"data:image/png;base64,..."}]
        @JavascriptInterface
        public String getShareTargets() {
            if (_shareCache != null) return _shareCache;
            try {
                PackageManager pm = getPackageManager();
                Intent send = new Intent(Intent.ACTION_SEND);
                send.setType("text/plain");
                java.util.List<android.content.pm.ResolveInfo> list = pm.queryIntentActivities(send, 0);
                final java.util.List<String> pri = java.util.Arrays.asList(
                    "com.whatsapp", "com.whatsapp.w4b", "org.telegram.messenger",
                    "com.facebook.lite", "com.facebook.orca", "com.facebook.katana",
                    "com.snapchat.android", "com.instagram.android", "com.twitter.android",
                    "com.google.android.apps.messaging", "com.google.android.gm");
                java.util.Collections.sort(list, (a, b) -> {
                    int ia = pri.indexOf(a.activityInfo.packageName);
                    int ib = pri.indexOf(b.activityInfo.packageName);
                    if (ia < 0) ia = 999;
                    if (ib < 0) ib = 999;
                    return ia - ib;
                });
                org.json.JSONArray out = new org.json.JSONArray();
                java.util.HashSet<String> seen = new java.util.HashSet<>();
                for (android.content.pm.ResolveInfo ri : list) {
                    String pkg = ri.activityInfo.packageName;
                    if (pkg.equals(getPackageName()) || !seen.add(pkg)) continue;
                    android.graphics.drawable.Drawable d = ri.loadIcon(pm);
                    android.graphics.Bitmap bmp = android.graphics.Bitmap.createBitmap(96, 96, android.graphics.Bitmap.Config.ARGB_8888);
                    android.graphics.Canvas cv = new android.graphics.Canvas(bmp);
                    d.setBounds(0, 0, 96, 96);
                    d.draw(cv);
                    java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
                    bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, bos);
                    org.json.JSONObject o = new org.json.JSONObject();
                    o.put("l", String.valueOf(ri.loadLabel(pm)));
                    o.put("p", pkg);
                    o.put("c", ri.activityInfo.name);
                    o.put("i", "data:image/png;base64," + android.util.Base64.encodeToString(bos.toByteArray(), android.util.Base64.NO_WRAP));
                    out.put(o);
                    if (out.length() >= 12) break;
                }
                _shareCache = out.toString();
            } catch (Exception e) {
                _shareCache = "[]";
            }
            return _shareCache;
        }

        // Opens Android's own full share sheet (the "More" button).
        @JavascriptInterface
        public void shareMore(String text) {
            runOnUiThread(() -> {
                try {
                    Intent i = new Intent(Intent.ACTION_SEND);
                    i.setType("text/plain");
                    i.putExtra(Intent.EXTRA_TEXT, text);
                    startActivity(Intent.createChooser(i, null));
                } catch (Exception e) { /* no chooser available */ }
            });
        }

        // Sends text straight to one specific app (no system chooser in between).
        @JavascriptInterface
        public boolean shareTo(String pkg, String cls, String text) {
            runOnUiThread(() -> {
                try {
                    Intent i = new Intent(Intent.ACTION_SEND);
                    i.setType("text/plain");
                    i.putExtra(Intent.EXTRA_TEXT, text);
                    i.setClassName(pkg, cls);
                    startActivity(i);
                } catch (Exception e) { /* app gone or refused */ }
            });
            return true;
        }

        @JavascriptInterface
        public String queueDownload(String url, String filename, String title, String poster) {
            return String.valueOf(PichaDownloads.queue(MainActivity.this, url, filename, title, poster));
        }

        @JavascriptInterface
        public boolean getWifiOnly() {
            return PichaDownloads.wifiOnly(MainActivity.this);
        }

        @JavascriptInterface
        public void setWifiOnly(boolean v) {
            PichaDownloads.setWifiOnly(MainActivity.this, v);
        }

        @JavascriptInterface
        public String getFreeBytes() {
            return String.valueOf(PichaDownloads.freeBytes());
        }

        @JavascriptInterface
        public String getDownloads() {
            return PichaDownloads.list(MainActivity.this);
        }

        @JavascriptInterface
        public String getProgress() {
            return PichaDownloads.progress(MainActivity.this);
        }

        @JavascriptInterface
        public void pauseDownload(long id) {
            PichaEngine.pause(MainActivity.this, id);
        }

        @JavascriptInterface
        public void resumeDownload(long id) {
            PichaEngine.resume(MainActivity.this, id);
        }

        @JavascriptInterface
        public boolean playDownload(long id) {
            return PichaDownloads.play(MainActivity.this, id);
        }

        @JavascriptInterface
        public boolean downloadExists(long id) {
            return PichaDownloads.exists(MainActivity.this, id);
        }

        @JavascriptInterface
        public void removeDownload(long id) {
            PichaDownloads.remove(MainActivity.this, id);
        }

        @JavascriptInterface
        public void openDownloads() {
            runOnUiThread(() -> webView.loadUrl(OFFLINE_URL + "#downloads"));
        }

        @JavascriptInterface
        public void openUploads() {
            runOnUiThread(() -> webView.loadUrl(OFFLINE_URL + "#uploads"));
        }

        @JavascriptInterface
        public void onSessionToken(String token) {
            if (token != null && !token.isEmpty() && !token.equals("null")) {
                PichaTokenManager.saveSession(MainActivity.this, token);
            }
        }

        @JavascriptInterface
        public boolean batteryExempt() { return ppBatteryExempt(); }

        @JavascriptInterface
        public void toggleBatteryExemption() { runOnUiThread(() -> ppToggleBattery()); }

        @JavascriptInterface
        public void exitApp() {
            runOnUiThread(() -> finish());
        }

        @JavascriptInterface
        public void toast(String msg) {
            runOnUiThread(() -> android.widget.Toast.makeText(MainActivity.this, msg, android.widget.Toast.LENGTH_SHORT).show());
        }

        @JavascriptInterface
        public void playSound(String name) {
            SoundFx.play(name);
        }

        @JavascriptInterface
        public void showCastButton(boolean show) {
            runOnUiThread(() -> {
                castForcedHidden = !show;
                if (castButton != null) {
                    castButton.setVisibility(show ? android.view.View.VISIBLE : android.view.View.GONE);
                }
            });
        }


    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        SecurityChannel.create(this);
        SoundFx.init(this);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        getWindow().setStatusBarColor(Color.BLACK);

        if (!true) {
            WebView fallback = new WebView(this);
            fallback.setBackgroundColor(Color.parseColor("#0f0f0f"));
            fallback.loadUrl(OFFLINE_URL);
            setContentView(fallback);
            return;
        }

        try {
            castContext = CastContext.getSharedInstance(this);
        } catch (Exception e) {
            castContext = null;
        }

        FrameLayout frame = new FrameLayout(this);

        webView = new PPWebView(this);
        webView.setVerticalScrollBarEnabled(false);
        webView.setHorizontalScrollBarEnabled(false);
        webView.setLayoutParams(new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT));
        webView.setBackgroundColor(Color.parseColor("#0f0f0f"));
        frame.addView(webView);

        // Cast button — top right, above the WebView
        castButton = new MediaRouteButton(this);
        CastButtonFactory.setUpMediaRouteButton(this, castButton);
        int size = (int) (40 * getResources().getDisplayMetrics().density);
        FrameLayout.LayoutParams castParams = new FrameLayout.LayoutParams(size, size);
        castParams.gravity = Gravity.TOP | Gravity.END;
        castParams.topMargin = (int) (10 * getResources().getDisplayMetrics().density);
        castParams.rightMargin = (int) (12 * getResources().getDisplayMetrics().density);
        castButton.setLayoutParams(castParams);
        castButton.setTag("castBtn");
        castButton.setVisibility(android.view.View.GONE);
        frame.addView(castButton);

        fullscreenContainer = new FrameLayout(this);
        fullscreenContainer.setLayoutParams(new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT));
        fullscreenContainer.setBackgroundColor(Color.BLACK);
        fullscreenContainer.setVisibility(android.view.View.GONE);
        frame.addView(fullscreenContainer);

        // --- splash overlay: stays up until the web app has painted ---
        getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0xFF0F0F0F));
        ppSplashWv = new android.webkit.WebView(this);
        ppSplashWv.setBackgroundColor(0xFF0F0F0F);
        ppSplashWv.getSettings().setJavaScriptEnabled(true);
        ppSplashWv.setLayoutParams(new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        ppSplashWv.setOnTouchListener((ppV, ppE) -> true);
        ppSplashWv.loadUrl("file:///android_asset/splash.html");
        frame.addView(ppSplashWv);

        ppSlowPill = new android.widget.TextView(this);
        ppSlowPill.setText("Slow connection");
        ppSlowPill.setTextColor(0xFFD9D9D9);
        ppSlowPill.setTextSize(12.5f);
        ppSlowPill.setTypeface(null, android.graphics.Typeface.BOLD);
        ppSlowPill.setPadding(ppDp(14), ppDp(6), ppDp(14), ppDp(6));
        android.graphics.drawable.GradientDrawable ppG = new android.graphics.drawable.GradientDrawable();
        ppG.setColor(0xF51C1C1C);
        ppG.setCornerRadius(ppDp(6));
        ppG.setStroke(1, 0x1AFFFFFF);
        ppSlowPill.setBackground(ppG);
        ppSlowPill.setAlpha(0f);
        ppSlowPill.setVisibility(android.view.View.GONE);
        FrameLayout.LayoutParams ppLp = new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT);
        ppLp.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
        ppLp.bottomMargin = ppDp(88);
        frame.addView(ppSlowPill, ppLp);
        ppSplashStart();

        setContentView(frame);

        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setMediaPlaybackRequiresUserGesture(false);
        settings.setAllowFileAccess(true);
        settings.setAllowContentAccess(true);
        settings.setLoadWithOverviewMode(true);
        settings.setUseWideViewPort(true);
        settings.setCacheMode(WebSettings.LOAD_DEFAULT);
        webView.setLayerType(android.view.View.LAYER_TYPE_HARDWARE, null);
        webView.setOverScrollMode(android.view.View.OVER_SCROLL_NEVER);
        settings.setUserAgentString(
            "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/123.0.0.0 Mobile Safari/537.36"
        );

        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1001);
            }
        }

        webView.addJavascriptInterface(new PichaJSBridge(), "PichaApp");
        ppShorts = new ShortsController(this, webView);
        webView.addJavascriptInterface(ppShorts, "PichaShorts");
        ppHome = new HomeController(this, webView);
        webView.addJavascriptInterface(ppHome, "PichaHome");
        webView.addJavascriptInterface(new FeedController(this, webView), "PichaFeedN");
        webView.addJavascriptInterface(new SearchController(this, webView), "PichaSearchN");
        webView.addJavascriptInterface(new Object() { @android.webkit.JavascriptInterface public boolean ok() { return true; } }, "PichaApk");
        final android.webkit.WebView ppTbW = webView;
        final android.widget.FrameLayout[] ppTb = new android.widget.FrameLayout[1];
        webView.addJavascriptInterface(new Object() {
            @android.webkit.JavascriptInterface public void show(final boolean on) {
                runOnUiThread(new Runnable() { @Override public void run() { try {
                    android.view.ViewGroup root = (android.view.ViewGroup) findViewById(android.R.id.content);
                    if (root == null) return;
                    float d = getResources().getDisplayMetrics().density;
                    if (ppTb[0] == null) {
                        if (!on) return;
                        android.widget.FrameLayout b = new android.widget.FrameLayout(MainActivity.this);
                        android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
                        g.setShape(android.graphics.drawable.GradientDrawable.OVAL); g.setColor(0xEB1B1B1B); g.setStroke(Math.round(d), 0x33FFFFFF);
                        b.setBackground(g);
                        final android.graphics.Path pth = androidx.core.graphics.PathParser.createPathFromPathData("M12 8l-6 6 1.41 1.41L12 10.83l4.59 4.58L18 14z");
                        final android.graphics.Paint pp = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG); pp.setColor(0xFFFFFFFF);
                        android.view.View ic = new android.view.View(MainActivity.this) {
                            @Override protected void onDraw(android.graphics.Canvas c) { float s = getWidth() / 24f; c.scale(s, s); c.drawPath(pth, pp); }
                        };
                        b.addView(ic, new android.widget.FrameLayout.LayoutParams(Math.round(26 * d), Math.round(26 * d), android.view.Gravity.CENTER));
                        b.setOnClickListener(new android.view.View.OnClickListener() { @Override public void onClick(android.view.View x) {
                            ppTbW.evaluateJavascript("window._ppTopGo&&window._ppTopGo()", null);
                        } });
                        final int slop = android.view.ViewConfiguration.get(MainActivity.this).getScaledTouchSlop();
                        b.setOnTouchListener(new android.view.View.OnTouchListener() {
                            float ox, oy, sx, sy; boolean drag;
                            @Override public boolean onTouch(android.view.View v, android.view.MotionEvent e) {
                                android.view.ViewGroup p = (android.view.ViewGroup) v.getParent();
                                int a = e.getActionMasked();
                                if (a == android.view.MotionEvent.ACTION_DOWN) {
                                    sx = e.getRawX(); sy = e.getRawY(); ox = v.getX() - sx; oy = v.getY() - sy; drag = false;
                                    v.animate().scaleX(0.92f).scaleY(0.92f).setDuration(80).start();
                                    if (p != null) p.requestDisallowInterceptTouchEvent(true);
                                    return true;
                                }
                                if (a == android.view.MotionEvent.ACTION_MOVE) {
                                    if (!drag && Math.abs(e.getRawX() - sx) + Math.abs(e.getRawY() - sy) > slop) drag = true;
                                    if (drag && p != null) {
                                        v.setX(Math.max(0f, Math.min(e.getRawX() + ox, p.getWidth() - v.getWidth())));
                                        v.setY(Math.max(0f, Math.min(e.getRawY() + oy, p.getHeight() - v.getHeight())));
                                    }
                                    return true;
                                }
                                if (a == android.view.MotionEvent.ACTION_UP || a == android.view.MotionEvent.ACTION_CANCEL) {
                                    v.animate().scaleX(1f).scaleY(1f).setDuration(100).start();
                                    if (!drag && a == android.view.MotionEvent.ACTION_UP) v.performClick();
                                    return true;
                                }
                                return true;
                            }
                        });
                        android.widget.FrameLayout.LayoutParams lp = new android.widget.FrameLayout.LayoutParams(Math.round(44 * d), Math.round(44 * d), android.view.Gravity.BOTTOM | android.view.Gravity.END);
                        lp.bottomMargin = Math.round(74 * d); lp.rightMargin = Math.round(14 * d);
                        b.setVisibility(android.view.View.GONE);
                        root.addView(b, lp);
                        ppTb[0] = b;
                    }
                    ppTb[0].setVisibility(on ? android.view.View.VISIBLE : android.view.View.GONE);
                } catch (Throwable t) { } } });
            }
        }, "PichaTop");
        CastHelper dlnaCast = new CastHelper(this, webView);
        webView.addJavascriptInterface(dlnaCast, "PichaChromecast");
        if (castButton != null) dlnaCast.attach(castButton);
        webView.addJavascriptInterface(new Object() {
            @android.webkit.JavascriptInterface
            public boolean get() {
                return getSharedPreferences("pp_prefs", MODE_PRIVATE).getBoolean("autofill", true);
            }
            @android.webkit.JavascriptInterface
            public void set(boolean on) {
                getSharedPreferences("pp_prefs", MODE_PRIVATE).edit().putBoolean("autofill", on).apply();
                runOnUiThread(() -> ppApplyAutofill(on));
            }
        }, "PPAutofill");
        ppApplyAutofill(getSharedPreferences("pp_prefs", MODE_PRIVATE).getBoolean("autofill", true));
        webView.addJavascriptInterface(new Object() {
            @android.webkit.JavascriptInterface
            public void want(boolean b) { pp_wantKb = b; }
        }, "PPKb");
        webView.addJavascriptInterface(new Object() {
            @android.webkit.JavascriptInterface public long clearUploadTemp() { UploadStore.sweepOrphans(MainActivity.this); return 0; }
            @android.webkit.JavascriptInterface public long deepClean() { return UploadStore.deepClean(MainActivity.this); }
            @android.webkit.JavascriptInterface public long tempBytes() { return VideoCompressor.tempBytes(MainActivity.this); }
            @android.webkit.JavascriptInterface public String listCopies() { return VideoCompressor.listCopies(MainActivity.this); }
            @android.webkit.JavascriptInterface public void deleteCopy(String name, long size) { VideoCompressor.deleteCopy(MainActivity.this, name, size); }
            @android.webkit.JavascriptInterface public String networkType() { return VideoCompressor.networkType(MainActivity.this); }
            @android.webkit.JavascriptInterface public void saveUpload(String json) { UploadStore.saveUpload(MainActivity.this, json); }
            @android.webkit.JavascriptInterface public void dropRecord(String key, String uploadId) { UploadStore.dropRecord(MainActivity.this, key, uploadId); }
            @android.webkit.JavascriptInterface public void finishUpload(String key, String uploadId) { UploadStore.finishUpload(MainActivity.this, key, uploadId); }
            @android.webkit.JavascriptInterface public void cancelUpload(String key, String uploadId) { UploadStore.cancelUpload(MainActivity.this, key, uploadId); }
            @android.webkit.JavascriptInterface public String listUploads() { return UploadStore.list(MainActivity.this); }
            @android.webkit.JavascriptInterface public String getPickedFolder() { String f = ppPickedFolder; return f == null ? "" : f; }
            @android.webkit.JavascriptInterface public String getPickedName() { String n = ppPickedName; ppPickedName = ""; return n == null ? "" : n; }
            @android.webkit.JavascriptInterface public String getUploadNet() { return UploadStore.getNet(MainActivity.this); }
            @android.webkit.JavascriptInterface public void setUploadNet(String v) { UploadStore.setNet(MainActivity.this, v); }
            @android.webkit.JavascriptInterface public boolean uploadAllowedNow() { return UploadStore.allowedNow(MainActivity.this); }
            @android.webkit.JavascriptInterface public void resumeNative(String key, String uid) { UploadService.begin(MainActivity.this, key, uid); }
            @android.webkit.JavascriptInterface public String liveUploads() { return UploadService.liveJson(); }
            @android.webkit.JavascriptInterface public boolean hasCopy(String name, long size) { return VideoCompressor.findCopy(MainActivity.this, name, size) != null; }
        }, "PichaTemp");
        { final java.lang.ref.WeakReference<MainActivity> ppW = new java.lang.ref.WeakReference<>(this); UploadService.slowCb = () -> { MainActivity a = ppW.get(); if (a != null) a.runOnUiThread(a::ppShowSlow); }; }
        new Thread(() -> UploadStore.sweepOrphans(MainActivity.this)).start();
        UploadStore.flush(this);
        try {
            ((android.net.ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE)).registerDefaultNetworkCallback(new android.net.ConnectivityManager.NetworkCallback() {
                @Override public void onAvailable(android.net.Network n) { UploadStore.flush(MainActivity.this); }
            });
        } catch (Throwable t) {}
        ppWatchAutofill();

        webView.setDownloadListener(new DownloadListener() {
            @Override
            public void onDownloadStart(String url, String userAgent,
                                        String contentDisposition, String mimeType,
                                        long contentLength) {
                if (mimeType != null && mimeType.toLowerCase().startsWith("text/html")) {
                    final String pageUrl = url, pageUa = userAgent;
                    new Thread(() -> {
                        try {
                            java.net.HttpURLConnection hc = (java.net.HttpURLConnection) new java.net.URL(pageUrl).openConnection();
                            hc.setRequestProperty("User-Agent", pageUa);
                            String hck = CookieManager.getInstance().getCookie(pageUrl);
                            if (hck != null) hc.setRequestProperty("Cookie", hck);
                            hc.setConnectTimeout(15000); hc.setReadTimeout(20000);
                            java.io.InputStream hin = hc.getInputStream();
                            java.io.ByteArrayOutputStream hbo = new java.io.ByteArrayOutputStream();
                            byte[] hbuf = new byte[8192]; int hn;
                            while ((hn = hin.read(hbuf)) > 0 && hbo.size() < 2000000) hbo.write(hbuf, 0, hn);
                            final String html = hbo.toString("UTF-8");
                            final String base = hc.getURL().toString();
                            runOnUiThread(() -> webView.loadDataWithBaseURL(base, html, "text/html", "UTF-8", null));
                        } catch (Exception e) {}
                    }).start();
                    return;
                }
                if (mimeType != null && mimeType.toLowerCase().startsWith("text/html")) {
                    final String pageUrl = url, pageUa = userAgent;
                    new Thread(() -> {
                        try {
                            java.net.HttpURLConnection hc = (java.net.HttpURLConnection) new java.net.URL(pageUrl).openConnection();
                            hc.setRequestProperty("User-Agent", pageUa);
                            String hck = CookieManager.getInstance().getCookie(pageUrl);
                            if (hck != null) hc.setRequestProperty("Cookie", hck);
                            hc.setConnectTimeout(15000); hc.setReadTimeout(20000);
                            java.io.InputStream hin = hc.getInputStream();
                            java.io.ByteArrayOutputStream hbo = new java.io.ByteArrayOutputStream();
                            byte[] hbuf = new byte[8192]; int hn;
                            while ((hn = hin.read(hbuf)) > 0 && hbo.size() < 2000000) hbo.write(hbuf, 0, hn);
                            final String html = hbo.toString("UTF-8");
                            final String base = hc.getURL().toString();
                            runOnUiThread(() -> webView.loadDataWithBaseURL(base, html, "text/html", "UTF-8", null));
                        } catch (Exception e) {}
                    }).start();
                    return;
                }
                boolean isApk = (mimeType != null && mimeType.contains("android.package-archive"))
                    || (contentDisposition != null && contentDisposition.toLowerCase().contains(".apk"))
                    || url.split("\\?")[0].toLowerCase().endsWith(".apk");
                if (isApk) { ppInstallApk(url, userAgent); return; }
                boolean vid = mimeType == null || mimeType.isEmpty() || mimeType.startsWith("video/") || mimeType.equals("application/octet-stream") || url.toLowerCase().contains(".mp4");
                if (!vid) {
                    DownloadManager.Request r2 = new DownloadManager.Request(Uri.parse(url));
                    r2.setMimeType(mimeType);
                    r2.addRequestHeader("User-Agent", userAgent);
                    String ck2 = CookieManager.getInstance().getCookie(url);
                    if (ck2 != null) r2.addRequestHeader("Cookie", ck2);
                    r2.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
                    r2.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, android.webkit.URLUtil.guessFileName(url, contentDisposition, mimeType));
                    ((DownloadManager) getSystemService(DOWNLOAD_SERVICE)).enqueue(r2);
                    return;
                }
                boolean vid = mimeType == null || mimeType.isEmpty() || mimeType.startsWith("video/") || mimeType.equals("application/octet-stream") || url.toLowerCase().contains(".mp4");
                if (!vid) {
                    DownloadManager.Request r2 = new DownloadManager.Request(Uri.parse(url));
                    r2.setMimeType(mimeType);
                    r2.addRequestHeader("User-Agent", userAgent);
                    String ck2 = CookieManager.getInstance().getCookie(url);
                    if (ck2 != null) r2.addRequestHeader("Cookie", ck2);
                    r2.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
                    r2.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, android.webkit.URLUtil.guessFileName(url, contentDisposition, mimeType));
                    ((DownloadManager) getSystemService(DOWNLOAD_SERVICE)).enqueue(r2);
                    return;
                }
                DownloadManager.Request request = new DownloadManager.Request(Uri.parse(url));
                request.setMimeType("video/mp4");
                request.addRequestHeader("User-Agent", userAgent);
                request.addRequestHeader("Cookie", CookieManager.getInstance().getCookie(url));
                request.setDescription("Downloading via Picha+...");
                request.setNotificationVisibility(
                    DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED
                );
                request.setDestinationInExternalPublicDir(
                    Environment.DIRECTORY_DOWNLOADS,
                    "picha_" + System.currentTimeMillis() + ".mp4"
                );
                DownloadManager dm = (DownloadManager) getSystemService(DOWNLOAD_SERVICE);
                dm.enqueue(request);
            }
        });

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                String url = request.getUrl().toString();
                // WhatsApp opens in app
                if (url.contains("wa.me") || url.startsWith("whatsapp://") ||
                    url.startsWith("fb://") || url.contains("facebook.com") ||
                    url.startsWith("snssdk") || url.startsWith("tiktok://") || url.contains("tiktok.com") ||
                    (!url.startsWith("http") && !url.startsWith("file"))) {
                    try {
                        Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
                        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                        startActivity(intent);
                    } catch (Exception e) {}
                    return true;
                }
                // Force downloads through DownloadManager instead of letting WebView
                // render video/mp4 URLs inline as a player.
                if (url.contains("/download?") || url.contains("/download-episode?")) {
                    DownloadManager.Request dmRequest = new DownloadManager.Request(Uri.parse(url));
                    dmRequest.setDescription("Downloading via Picha+...");
                    dmRequest.setNotificationVisibility(
                        DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED
                    );
                    dmRequest.setDestinationInExternalPublicDir(
                        Environment.DIRECTORY_DOWNLOADS,
                        "picha_" + System.currentTimeMillis() + ".mp4"
                    );
                    dmRequest.setAllowedOverMetered(true);
                    dmRequest.setAllowedOverRoaming(true);
                    dmRequest.setAllowedNetworkTypes(
                        DownloadManager.Request.NETWORK_WIFI | DownloadManager.Request.NETWORK_MOBILE
                    );
                    DownloadManager dm = (DownloadManager) getSystemService(DOWNLOAD_SERVICE);
                    dm.enqueue(dmRequest);
                    android.widget.Toast.makeText(
                        MainActivity.this, "Download started", android.widget.Toast.LENGTH_SHORT
                    ).show();
                    return true;
                }
                // Google OAuth must open in external browser (WebView blocked by Google)
                // Check connectivity before loading anything
                if (!isConnected()) {
                    view.loadUrl(OFFLINE_URL);
                    return true;
                }
                view.loadUrl(url);
                return true;
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                view.evaluateJavascript(
                    "(function(){ return localStorage.getItem('pichaplus_session'); })()",
                    value -> {
                        if (value != null && !value.equals("null")) {
                            String token = value.replace("\"", "");
                            PichaTokenManager.saveSession(MainActivity.this, token);
                        }
                    }
                );
                // Only show cast button on main app page
                boolean isMainPage = isPichaMain(url);
                if (castButton != null) {
                    castForcedHidden = false;
                    castButton.setVisibility(isMainPage ? android.view.View.VISIBLE : android.view.View.GONE);
                }
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest request,
                                        WebResourceError error) {
                if (request.isForMainFrame() &&
                    isPichaMain(request.getUrl().toString())) {
                    final WebView ppWv = view; final String ppFu = request.getUrl().toString(); final int ppEc = error.getErrorCode();
                    long ppNow = android.os.SystemClock.uptimeMillis();
                    if (isConnected() && ppNow - ppRetryAt > 15000) {
                        ppRetryAt = ppNow;
                        ppWv.postDelayed(new Runnable() { @Override public void run() { ppWv.loadUrl(ppFu); } }, 1200);
                    } else {
                        if (isConnected()) android.widget.Toast.makeText(MainActivity.this, "net err " + ppEc, android.widget.Toast.LENGTH_LONG).show();
                        ppWv.loadUrl(OFFLINE_URL);
                    }
                }
            }
        });

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView wv, ValueCallback<Uri[]> cb, FileChooserParams params) {
                if (pichaFileCallback != null) pichaFileCallback.onReceiveValue(null);
                pichaFileCallback = cb;
                try {
                    Intent pi = params.createIntent();
                    if (android.os.Build.VERSION.SDK_INT >= 33 && !ppAskedVideoPerm
                            && checkSelfPermission(Manifest.permission.READ_MEDIA_VIDEO) != PackageManager.PERMISSION_GRANTED) {
                        ppAskedVideoPerm = true;
                        ppPendingIntent = pi;
                        ppVideoPerm.launch(Manifest.permission.READ_MEDIA_VIDEO);
                    } else {
                        pichaFilePicker.launch(pi);
                    }
                }
                catch (Exception e) { pichaFileCallback = null; return false; }
                return true;
            }
            @Override
            public void onShowCustomView(android.view.View view, CustomViewCallback callback) {
                if (customView != null) {
                    callback.onCustomViewHidden();
                    return;
                }
                customView = view;
                customViewCallback = callback;
                fullscreenContainer.addView(view, new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT));
                fullscreenContainer.setVisibility(android.view.View.VISIBLE);
                fullscreenContainer.bringToFront();
                setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
                hideSystemUI();
            }

            @Override
            public void onHideCustomView() {
                if (customView == null) return;
                fullscreenContainer.removeView(customView);
                fullscreenContainer.setVisibility(android.view.View.GONE);
                customView = null;
                if (customViewCallback != null) {
                    customViewCallback.onCustomViewHidden();
                    customViewCallback = null;
                }
                setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);
                showSystemUI();
            }
        });

        if (isConnected()) {
            AppStatusChecker.fetch(status -> {
                if (status.maintenance) {
                    Intent intent = new Intent(MainActivity.this, MaintenanceActivity.class);
                    intent.putExtra("title", status.title);
                    intent.putExtra("message", status.message);
                    intent.putExtra("endTime", status.endTime);
                    intent.putExtra("statusCode", status.statusCode);
                    startActivity(intent);
                    finish();
                } else {
                    ppLoadHome();
                }
            });
        } else {
            webView.loadUrl(OFFLINE_URL);
        }

        // Also intercept any navigation attempt when offline
        webView.setNetworkAvailable(isConnected());
    }

    private android.webkit.WebView ppSplashWv;
    private android.widget.TextView ppSlowPill;
    private boolean ppSplashGone = false, ppReady = false, ppHomeLoaded = false;
    private long ppSplashT0 = 0;
    private final android.os.Handler ppH = new android.os.Handler(android.os.Looper.getMainLooper());

    private int ppDp(int v) { return (int) (v * getResources().getDisplayMetrics().density + 0.5f); }

    private boolean ppIsSlow() {
        try {
            if (android.os.Build.VERSION.SDK_INT < 23) return false;
            android.net.ConnectivityManager cm = (android.net.ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
            android.net.Network n = cm.getActiveNetwork();
            android.net.NetworkCapabilities c = n == null ? null : cm.getNetworkCapabilities(n);
            if (c != null) {
                int kbps = c.getLinkDownstreamBandwidthKbps();
                if (kbps > 0 && kbps < 1500) return true;
            }
        } catch (Throwable ignored) {}
        return false;
    }

    private void ppShowSlow() {
        if (ppSlowPill == null) return;
        ppSlowPill.animate().cancel();
        ppSlowPill.setVisibility(android.view.View.VISIBLE);
        ppSlowPill.setAlpha(0f);
        ppSlowPill.animate().alpha(1f).setDuration(200).start();
        ppH.postDelayed(() -> {
            if (ppSlowPill == null) return;
            ppSlowPill.animate().alpha(0f).setDuration(250)
                .withEndAction(() -> { if (ppSlowPill != null) ppSlowPill.setVisibility(android.view.View.GONE); }).start();
        }, 3200);
    }

    private void ppLoadHome() {
        if (ppHomeLoaded || isFinishing()) return;
        ppHomeLoaded = true;
        webView.loadUrl(HOME_URL);
    }

    private void ppSplashStart() {
        ppSplashT0 = android.os.SystemClock.uptimeMillis();
        if (ppIsSlow()) ppShowSlow();
        ppH.postDelayed(() -> { if (!ppSplashGone && !ppReady) ppShowSlow(); }, 1500);
        ppH.post(() -> { if (isConnected()) ppLoadHome(); });
        ppH.postDelayed(() -> { if (isConnected()) ppLoadHome(); }, 3000);
        ppH.postDelayed(this::ppPoll, 300);
    }

    private void ppPoll() {
        if (ppSplashGone || isFinishing()) return;
        long age = android.os.SystemClock.uptimeMillis() - ppSplashT0;
        if (age >= 30000) { ppHideSplash(); return; }
        String u = webView != null ? webView.getUrl() : null;
        if (u != null && u.startsWith(OFFLINE_URL)) ppReady = true;
        if (!ppReady && u != null && webView != null) {
            webView.evaluateJavascript(
                "(function(){try{return !document.getElementById('app-splash')&&!!document.querySelector('.card:not(.skeleton-card)')}catch(e){return false}})()",
                ppVal -> { if ("true".equals(ppVal)) ppReady = true; });
        }
        if (ppReady && age >= 5500) { ppHideSplash(); return; }
        ppH.postDelayed(this::ppPoll, 150);
    }

    public boolean ppSplashUp() { return !ppSplashGone; }

    private void ppHideSplash() {
        if (ppSplashGone) return;
        ppSplashGone = true;
        try { if (ppHome != null) ppHome.splashGone(); } catch (Throwable ignored) {}
        final android.webkit.WebView w = ppSplashWv;
        if (w == null) return;
        w.animate().alpha(0f).setDuration(350).withEndAction(() -> {
            try { ((android.view.ViewGroup) w.getParent()).removeView(w); w.destroy(); } catch (Throwable ignored) {}
            ppSplashWv = null;
        }).start();
    }

    private volatile boolean pp_wantKb = false;
    private long pp_lostFocusAt = 0;

    private void ppShowKb(long delay) {
        if (webView == null) return;
        webView.postDelayed(() -> {
            if (!pp_wantKb) return;
            webView.requestFocus();
            android.view.inputmethod.InputMethodManager imm =
                (android.view.inputmethod.InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
            if (imm != null) imm.showSoftInput(webView, 0);
        }, delay);
    }

    private void ppWatchAutofill() {
        if (android.os.Build.VERSION.SDK_INT < 26) return;
        android.view.autofill.AutofillManager am =
            getSystemService(android.view.autofill.AutofillManager.class);
        if (am == null) return;
        am.registerCallback(new android.view.autofill.AutofillManager.AutofillCallback() {
            private void h(int event) {
                if (event == EVENT_INPUT_SHOWN || event == EVENT_INPUT_HIDDEN) {
                    ppShowKb(60); ppShowKb(250); ppShowKb(600);
                }
            }
            @Override public void onAutofillEvent(android.view.View v, int event) { h(event); }
            @Override public void onAutofillEvent(android.view.View v, int virtualId, int event) { h(event); }
        });
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (!hasFocus) { pp_lostFocusAt = System.currentTimeMillis(); return; }
        if (pp_wantKb && System.currentTimeMillis() - pp_lostFocusAt < 1500) ppShowKb(50);
    }

    static volatile boolean ppAutofillOn = true;
    private Boolean ppLastAutofill = null;

    private void ppInstallApk(String url, String ua) {
        try {
            if (android.os.Build.VERSION.SDK_INT >= 26 && !getPackageManager().canRequestPackageInstalls()) {
                android.widget.Toast.makeText(this, "Allow installs from Picha+, come back, then tap Download again", android.widget.Toast.LENGTH_LONG).show();
                startActivity(new Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + getPackageName())));
                return;
            }
            final DownloadManager dm = (DownloadManager) getSystemService(DOWNLOAD_SERVICE);
            DownloadManager.Request r = new DownloadManager.Request(Uri.parse(url));
            r.setMimeType("application/vnd.android.package-archive");
            r.addRequestHeader("User-Agent", ua);
            String ck = CookieManager.getInstance().getCookie(url);
            if (ck != null) r.addRequestHeader("Cookie", ck);
            r.setTitle("Picha+ update");
            r.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            r.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, "MyPicha-update-" + System.currentTimeMillis() + ".apk");
            final long id = dm.enqueue(r);
            android.widget.Toast.makeText(this, "Downloading update...", android.widget.Toast.LENGTH_SHORT).show();
            android.content.BroadcastReceiver rc = new android.content.BroadcastReceiver() {
                @Override public void onReceive(android.content.Context c, Intent i) {
                    if (i.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1) != id) return;
                    try { unregisterReceiver(this); } catch (Exception e) {}
                    Uri u = dm.getUriForDownloadedFile(id);
                    if (u == null) { android.widget.Toast.makeText(MainActivity.this, "Update download failed", android.widget.Toast.LENGTH_LONG).show(); return; }
                    Intent in = new Intent(Intent.ACTION_VIEW);
                    in.setDataAndType(u, "application/vnd.android.package-archive");
                    in.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(in);
                }
            };
            android.content.IntentFilter f = new android.content.IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE);
            if (android.os.Build.VERSION.SDK_INT >= 33) registerReceiver(rc, f, android.content.Context.RECEIVER_EXPORTED); else registerReceiver(rc, f);
        } catch (Exception e) {}
    }

    static class PPWebView extends WebView {
        PPWebView(android.content.Context c) { super(c); swInit(); }
        private volatile int swVerdict, swSkL, swSkR;
        private volatile float swTop, swH, swTopR, swHR;
        private volatile String swFn = "_ppNatFeedGo";
        private int swMode = 2, swDir = -1, swKind = 1;
        private float swX0, swY0, swLx, swDx, swV;
        private long swLt, swUpT;
        private boolean swReady, swUp, swUpOk;
        private int swGen, swTopPx, swHhPx;
        private android.widget.FrameLayout swBox;
        private android.widget.ImageView swImg;
        private android.view.View swSk;
        private android.view.ViewGroup swHost;
        private final Runnable swDrop = new Runnable() { @Override public void run() { swDropBox(); } };
        private final Runnable swWatch = new Runnable() { @Override public void run() { if (swMode == 1 && !swReady) { swDropBox(); swMode = 2; } } };
        private void swInit() {
            addJavascriptInterface(new Object() {
                @android.webkit.JavascriptInterface public void touch(boolean ok, float top, float h) {
                    swTop = top; swH = h; swTopR = top; swHR = h; swSkL = 1; swSkR = 0; swFn = "_ppNatFeedGo"; swVerdict = ok ? 2 : 1;
                }
                @android.webkit.JavascriptInterface public void touch2(boolean ok, float top, float h, int skL, int skR, String fn) {
                    swTop = top; swH = h; swTopR = top; swHR = h; swSkL = skL; swSkR = skR;
                    swFn = (fn != null && fn.matches("[A-Za-z_][A-Za-z0-9_]*")) ? fn : "_ppNatFeedGo";
                    swVerdict = ok ? 2 : 1;
                }
                @android.webkit.JavascriptInterface public void touch3(boolean ok, float topL, float hL, float topR, float hR, int skL, int skR, String fn) {
                    swTop = topL; swH = hL; swTopR = topR; swHR = hR; swSkL = skL; swSkR = skR;
                    swFn = (fn != null && fn.matches("[A-Za-z_][A-Za-z0-9_]*")) ? fn : "_ppNatFeedGo";
                    swVerdict = ok ? 2 : 1;
                }
                @android.webkit.JavascriptInterface public void done() { PPWebView.this.post(swDrop); }
            }, "PichaFeedSwipe");
        }
        private void swDropBox() {
            removeCallbacks(swDrop); removeCallbacks(swWatch);
            swGen++;
            android.view.View b = swBox; android.view.ViewGroup hs = swHost;
            android.view.View iv = swImg, sk = swSk;
            swBox = null; swImg = null; swSk = null; swHost = null; swReady = false; swUp = false;
            if (swMode == 3) swMode = 2;
            if (iv instanceof android.widget.ImageView) { try { ((android.widget.ImageView) iv).setImageDrawable(null); } catch (Throwable t) { } }
            if (b != null && hs != null) { try { if (iv != null) iv.animate().cancel(); if (sk != null) sk.animate().cancel(); hs.removeView(b); } catch (Throwable t) { } }
        }
        private android.app.Activity swActivity() {
            android.content.Context c = getContext();
            while (c instanceof android.content.ContextWrapper) {
                if (c instanceof android.app.Activity) return (android.app.Activity) c;
                c = ((android.content.ContextWrapper) c).getBaseContext();
            }
            return null;
        }
        @Override
        public boolean dispatchTouchEvent(android.view.MotionEvent ev) {
            try { if (swHandle(ev)) return true; } catch (Throwable t) { swMode = 2; }
            return super.dispatchTouchEvent(ev);
        }
        private boolean swHandle(android.view.MotionEvent ev) {
            int a = ev.getActionMasked();
            if (swMode == 3) return true;
            float d = getResources().getDisplayMetrics().density;
            if (a == android.view.MotionEvent.ACTION_DOWN) {
                swMode = 2;
                if (swBox != null) return false;
                if (!(getParent() instanceof android.widget.FrameLayout) || getWidth() <= 0) return false;
                float rx = ev.getRawX();
                if (rx < 28 * d || rx > getWidth() - 28 * d) return false;
                if (ev.getY() > getHeight() - 90 * d) return false;
                swVerdict = 0; swMode = 0;
                swX0 = rx; swY0 = ev.getRawY();
                return false;
            }
            if (swMode == 2) return false;
            if (swMode == 0) {
                if (a == android.view.MotionEvent.ACTION_POINTER_DOWN || a == android.view.MotionEvent.ACTION_UP || a == android.view.MotionEvent.ACTION_CANCEL) { swMode = 2; return false; }
                if (a != android.view.MotionEvent.ACTION_MOVE) return false;
                float dx0 = ev.getRawX() - swX0, dy0 = ev.getRawY() - swY0, thr = 8 * d;
                if (Math.abs(dx0) < thr && Math.abs(dy0) < thr) return false;
                if (!(Math.abs(dx0) > Math.abs(dy0) * 1.2f)) { swMode = 2; return false; }
                int v = swVerdict;
                if (v == 1) { swMode = 2; return false; }
                if (v == 0) return false;
                int dir = dx0 < 0 ? -1 : 1;
                if ((dir < 0 ? swSkL : swSkR) == 0) { swMode = 2; return false; }
                swDir = dir;
                swBegin(ev);
            }
            if (a == android.view.MotionEvent.ACTION_MOVE) {
                float raw = ev.getRawX() - swX0;
                float dx = swDir < 0 ? Math.min(0f, raw) : Math.max(0f, raw);
                long t = ev.getEventTime();
                if (t > swLt) swV = (ev.getRawX() - swLx) / (t - swLt);
                swLx = ev.getRawX(); swLt = t; swDx = dx;
                if (swReady) swApply(dx);
                return true;
            }
            if (a == android.view.MotionEvent.ACTION_UP || a == android.view.MotionEvent.ACTION_CANCEL) {
                boolean ok = a == android.view.MotionEvent.ACTION_UP;
                if (swReady) swRelease(ev.getEventTime(), ok);
                else { swUp = true; swUpOk = ok; swUpT = ev.getEventTime(); }
                return true;
            }
            return true;
        }
        private void swApply(float dx) {
            if (swImg != null) swImg.setTranslationX(dx);
            if (swSk != null) swSk.setTranslationX((swDir < 0 ? getWidth() : -getWidth()) + dx);
        }
        private void swBegin(android.view.MotionEvent ev) {
            swMode = 1; swReady = false; swUp = false;
            swKind = swDir < 0 ? swSkL : swSkR;
            android.view.MotionEvent cx = android.view.MotionEvent.obtain(ev);
            cx.setAction(android.view.MotionEvent.ACTION_CANCEL);
            super.dispatchTouchEvent(cx);
            cx.recycle();
            try { getParent().requestDisallowInterceptTouchEvent(true); } catch (Throwable t) { }
            float d = getResources().getDisplayMetrics().density;
            swHost = (android.view.ViewGroup) getParent();
            swTopPx = Math.round((swDir < 0 ? swTop : swTopR) * d);
            swHhPx = Math.max(Math.round((swDir < 0 ? swH : swHR) * d), Math.round(200 * d));
            try { android.view.View fr = swHost.findViewWithTag("ppFeedRv2"); if (fr != null && fr.getParent() == swHost && fr.getVisibility() == android.view.View.VISIBLE && fr.getHeight() > 0) { int ppWt = swTopPx; int ppBt = fr.getTop() + fr.getHeight(); boolean ppSc = fr.canScrollVertically(-1); if (ppSc) { swTopPx = fr.getTop(); swHhPx = fr.getHeight(); } else { swTopPx = Math.max(fr.getTop(), ppWt); swHhPx = Math.max(Math.round(200 * d), ppBt - swTopPx); } } } catch (Throwable t) { }
            swX0 = ev.getRawX(); swLx = swX0; swLt = ev.getEventTime(); swV = 0f; swDx = 0f;
            final int gen = ++swGen;
            postDelayed(swWatch, 800);
            swCapture(gen);
        }
        private void swCapture(final int gen) {
            final int w = getWidth(), top = swTopPx, hh = swHhPx;
            final android.graphics.Bitmap bmp;
            try { bmp = android.graphics.Bitmap.createBitmap(w, hh, android.graphics.Bitmap.Config.ARGB_8888); }
            catch (Throwable t) { swReadyWith(null, gen); return; }
            boolean started = false;
            if (android.os.Build.VERSION.SDK_INT >= 26) {
                try {
                    android.app.Activity act = swActivity();
                    if (act != null) {
                        int[] loc = new int[2];
                        getLocationInWindow(loc);
                        android.graphics.Rect r = new android.graphics.Rect(loc[0], loc[1] + top, loc[0] + w, loc[1] + top + hh);
                        android.view.PixelCopy.request(act.getWindow(), r, bmp, new android.view.PixelCopy.OnPixelCopyFinishedListener() {
                            @Override public void onPixelCopyFinished(int result) {
                                if (result == android.view.PixelCopy.SUCCESS) swReadyWith(bmp, gen);
                                else swDrawFallback(bmp, gen);
                            }
                        }, new android.os.Handler(android.os.Looper.getMainLooper()));
                        started = true;
                    }
                } catch (Throwable t) { started = false; }
            }
            if (!started) swDrawFallback(bmp, gen);
        }
        private void swDrawFallback(android.graphics.Bitmap bmp, int gen) {
            if (gen != swGen) return;
            try {
                android.graphics.Canvas c = new android.graphics.Canvas(bmp);
                c.translate(0, -swTopPx);
                draw(c);
                swReadyWith(bmp, gen);
            } catch (Throwable t) { swReadyWith(null, gen); }
        }
        private void swReadyWith(android.graphics.Bitmap bmp, int gen) {
            if (gen != swGen || swHost == null || swBox != null) return;
            android.content.Context ctx = getContext();
            android.widget.FrameLayout box = new android.widget.FrameLayout(ctx);
            box.setBackgroundColor(swKind == 1 ? 0xFF000000 : 0xFF0F0F0F);
            box.setClipChildren(true);
            android.widget.ImageView iv = new android.widget.ImageView(ctx);
            iv.setScaleType(android.widget.ImageView.ScaleType.FIT_XY);
            if (bmp != null) iv.setImageBitmap(bmp); else iv.setBackgroundColor(0xFF0F0F0F);
            box.addView(iv, new android.widget.FrameLayout.LayoutParams(-1, -1));
            android.view.View sk = new SwSkel(ctx, swKind);
            box.addView(sk, new android.widget.FrameLayout.LayoutParams(-1, -1));
            android.widget.FrameLayout.LayoutParams lp = new android.widget.FrameLayout.LayoutParams(-1, swHhPx);
            lp.topMargin = swTopPx;
            int swIx = swHost.indexOfChild(this);
            android.view.View swF = swHost.findViewWithTag("ppHomeRv");
            if (swF != null && swF.getParent() == swHost) swIx = Math.max(swIx, swHost.indexOfChild(swF));
            android.view.View swP = swHost.findViewWithTag("ppHomePtr");
            if (swP != null && swP.getParent() == swHost) swIx = Math.max(swIx, swHost.indexOfChild(swP));
            android.view.View swFd = swHost.findViewWithTag("ppFeedRv2");
            if (swFd != null && swFd.getParent() == swHost) swIx = Math.max(swIx, swHost.indexOfChild(swFd));
            swHost.addView(box, swIx + 1, lp);
            swBox = box; swImg = iv; swSk = sk; swReady = true;
            removeCallbacks(swWatch);
            swApply(swDx);
            if (swUp) swRelease(swUpT, swUpOk);
        }
        private void swRelease(long evT, boolean up) {
            float W = getWidth(), d = getResources().getDisplayMetrics().density;
            float dx = swDx;
            final int dir = swDir;
            final String fn = swFn;
            float vel = (evT - swLt > 80) ? 0f : (dir < 0 ? -swV : swV);
            final boolean commit = up && W > 0 && (Math.abs(dx) / W >= 0.14f || vel >= 0.22f * d);
            final android.view.View iv = swImg, sk = swSk;
            if (iv == null || sk == null) { swDropBox(); swMode = 2; return; }
            swMode = 3;
            long dur = 190;
            if (commit) {
                float remain = Math.max(40f * d, W - Math.abs(dx));
                float v = Math.max(0f, vel);
                if (v > 0.05f * d) dur = Math.round(Math.min(190f, Math.max(170f, 2f * remain / v)));
            }
            android.view.animation.Interpolator ip = new android.view.animation.DecelerateInterpolator(commit ? 1.4f : 1.8f);
            iv.animate().translationX(commit ? dir * W : 0f).setDuration(dur).setInterpolator(ip).start();
            sk.animate().translationX(commit ? 0f : -dir * W).setDuration(dur).setInterpolator(ip).withEndAction(new Runnable() {
                @Override public void run() {
                    if (commit) {
                        evaluateJavascript("window." + fn + "&&window." + fn + "(" + dir + ")", null);
                        postDelayed(swDrop, 1500);
                    } else {
                        swDropBox();
                    }
                }
            }).start();
        }
        static final class SwSkel extends android.view.View {
            private final int kind;
            private final android.graphics.Paint bg = new android.graphics.Paint();
            private final android.graphics.Paint card = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
            private final android.graphics.Paint bar = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
            private final android.graphics.RectF rf = new android.graphics.RectF();
            SwSkel(android.content.Context c, int kind) {
                super(c);
                this.kind = kind;
                bg.setColor(kind == 1 ? 0xFF000000 : 0xFF0F0F0F);
                card.setColor(kind == 1 ? 0xFF1B1B1B : 0xFF181818);
                bar.setColor(kind == 1 ? 0xFF1B1B1B : 0xFF242424);
            }
            private void rr(android.graphics.Canvas cv, android.graphics.Paint p, float l, float t, float r, float b, float rad) { rf.set(l, t, r, b); cv.drawRoundRect(rf, rad, rad, p); }
            @Override protected void onDraw(android.graphics.Canvas cv) {
                float w = getWidth(), h = getHeight(), d = getResources().getDisplayMetrics().density;
                cv.drawRect(0, 0, w, h, bg);
                if (kind == 1) {
                    float x = 16 * d, avail = w - 32 * d;
                    for (int i = 0; i < 5; i++) cv.drawCircle(w - 34 * d, h - (250 + i * 56) * d, 20 * d, bar);
                    rr(cv, bar, x, h - 201.5f * d, x + 46 * d, h - 155.5f * d, 12 * d);
                    rr(cv, bar, x, h - 144.5f * d, x + 90 * d, h - 136.5f * d, 4 * d);
                    rr(cv, bar, x, h - 127.5f * d, x + avail * 0.8f, h - 109.5f * d, 6 * d);
                    rr(cv, bar, x, h - 103.5f * d, x + avail * 0.55f, h - 85.5f * d, 6 * d);
                    rr(cv, bar, x, h - 76f * d, x + avail * 0.95f, h - 63.5f * d, 5 * d);
                    rr(cv, bar, x, h - 57f * d, x + avail * 0.7f, h - 45.5f * d, 5 * d);
                    rr(cv, bar, x, h - 23.5f * d, x + avail * 0.9f, h - 22.5f * d, 1 * d);
                } else if (kind == 4) {
                    float x = 16 * d;
                    cv.drawCircle(w - 34 * d, 30 * d, 16 * d, bar);
                    cv.drawCircle(w - 84 * d, 30 * d, 16 * d, bar);
                    cv.drawCircle(w - 134 * d, 30 * d, 16 * d, bar);
                    rr(cv, bar, x, 18 * d, x + 130 * d, 42 * d, 8 * d);
                    float hy = 62 * d, hb = hy + 290 * d;
                    cv.drawRect(0, hy, w, hb, card);
                    rr(cv, bar, x, hb - 128 * d, x + 190 * d, hb - 96 * d, 6 * d);
                    rr(cv, bar, x, hb - 84 * d, x + (w - 2 * x) * 0.8f, hb - 70 * d, 5 * d);
                    rr(cv, bar, x, hb - 60 * d, x + (w - 2 * x) * 0.55f, hb - 46 * d, 5 * d);
                    rr(cv, bar, x, hb - 36 * d, x + 110 * d, hb - 4 * d, 8 * d);
                    float dy = hb + 14 * d;
                    cv.drawCircle(w / 2f - 24 * d, dy, 3 * d, bar);
                    rr(cv, bar, w / 2f - 14 * d, dy - 3 * d, w / 2f + 14 * d, dy + 3 * d, 3 * d);
                    cv.drawCircle(w / 2f + 24 * d, dy, 3 * d, bar);
                    float y = dy + 26 * d, pw = 112 * d, ph = 165 * d;
                    while (y < h) {
                        rr(cv, bar, x, y, x + 150 * d, y + 18 * d, 6 * d);
                        y += 30 * d;
                        for (float px = x; px < w; px += pw + 10 * d) rr(cv, card, px, y, px + pw, y + ph, 10 * d);
                        y += ph + 24 * d;
                    }
                } else if (kind == 2) {
                    float x = 12 * d, y = 12 * d, avail = w - 24 * d;
                    rr(cv, bar, x, y, x + 150 * d, y + 20 * d, 6 * d);
                    y += 34 * d;
                    for (int i = 0; i < 3; i++) {
                        float cx = x + i * 118 * d;
                        rr(cv, card, cx, y, cx + 108 * d, y + 150 * d, 12 * d);
                        cv.drawCircle(cx + 54 * d, y + 40 * d, 29 * d, bar);
                        rr(cv, bar, cx + 19 * d, y + 82 * d, cx + 89 * d, y + 93 * d, 5 * d);
                        rr(cv, bar, cx + 31 * d, y + 100 * d, cx + 77 * d, y + 109 * d, 4 * d);
                        rr(cv, bar, cx + 10 * d, y + 118 * d, cx + 98 * d, y + 140 * d, 8 * d);
                    }
                    y += 166 * d;
                    rr(cv, card, x, y, x + 64 * d, y + 34 * d, 17 * d);
                    rr(cv, card, x + 72 * d, y, x + 164 * d, y + 34 * d, 17 * d);
                    rr(cv, card, w - 12 * d - 120 * d, y, w - 12 * d, y + 34 * d, 17 * d);
                    y += 50 * d;
                    while (y < h) {
                        cv.drawCircle(x + 27 * d, y + 27 * d, 27 * d, card);
                        rr(cv, card, x + 66 * d, y + 8 * d, x + 66 * d + (avail - 66 * d) * 0.55f, y + 24 * d, 6 * d);
                        rr(cv, card, x + 66 * d, y + 32 * d, x + 66 * d + (avail - 66 * d) * 0.3f, y + 44 * d, 6 * d);
                        y += 66 * d;
                    }
                } else {
                    float m = 15 * d, gap = 11 * d, cw = (w - 2 * m - gap) / 2f, ch = 110 * d, y = 16 * d;
                    while (y < h) {
                        rr(cv, card, m, y, m + cw, y + ch, 18 * d);
                        rr(cv, card, m + cw + gap, y, m + 2 * cw + gap, y + ch, 18 * d);
                        y += ch + gap;
                    }
                }
            }
        }
        @Override
        public void onProvideAutofillVirtualStructure(android.view.ViewStructure structure, int flags) {
            if (ppAutofillOn) super.onProvideAutofillVirtualStructure(structure, flags);
        }
        @Override
        public void autofill(android.util.SparseArray<android.view.autofill.AutofillValue> values) {
            if (ppAutofillOn) super.autofill(values);
        }
    }

    private void ppApplyAutofill(boolean on) {
        ppAutofillOn = on;
        if (android.os.Build.VERSION.SDK_INT < 26 || webView == null) return;
        int mode = on
            ? android.view.View.IMPORTANT_FOR_AUTOFILL_AUTO
            : android.view.View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS;
        getWindow().getDecorView().setImportantForAutofill(mode);
        webView.setImportantForAutofill(mode);
        if (ppLastAutofill == null || ppLastAutofill.booleanValue() != on) {
            ppLastAutofill = on;
            android.view.autofill.AutofillManager am =
                getSystemService(android.view.autofill.AutofillManager.class);
            if (am != null) am.cancel();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (ppShorts != null) ppShorts.hostPause();
        if (webView != null) {
            webView.evaluateJavascript("try{if(typeof flushProgress==='function')flushProgress();}catch(e){}", null);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (ppShorts != null) ppShorts.hostResume();
        ppApplyAutofill(getSharedPreferences("pp_prefs", MODE_PRIVATE).getBoolean("autofill", true));
    }

    private ShortsController ppShorts;

    @Override
    protected void onDestroy() {
        if (ppShorts != null) ppShorts.release();
        super.onDestroy();
    }

    private void hideSystemUI() {
        getWindow().getDecorView().setSystemUiVisibility(
            android.view.View.SYSTEM_UI_FLAG_LAYOUT_STABLE
            | android.view.View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
            | android.view.View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
            | android.view.View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
            | android.view.View.SYSTEM_UI_FLAG_FULLSCREEN
            | android.view.View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
    }

    private void showSystemUI() {
        getWindow().getDecorView().setSystemUiVisibility(
            android.view.View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
    }

    private long ppLastBack = 0;
    private android.widget.Toast ppBackToast;
    private HomeController ppHome;
    private long ppRetryAt = 0;

    @Override
    public void onBackPressed() {
        if (FeedController.handleBack()) return;
        if (ppHome != null && ppHome.closeMenuIfOpen()) return;
        webView.evaluateJavascript(
            "(function(){try{return !!(window.__ppShareClose&&window.__ppShareClose())||!!(window.__ppCrBackKey&&window.__ppCrBackKey());}catch(e){return false;}})()",
            new android.webkit.ValueCallback<String>() {
                @Override public void onReceiveValue(String v) {
                    if ("true".equals(v)) return;
                    ppBackRest();
                }
            });
    }

    private void ppBackRest() {
        if (ppShorts != null && ppShorts.handleBack()) return;
        if (customView != null) {
            webView.getWebChromeClient().onHideCustomView();
        } else if (webView.getUrl() != null && webView.getUrl().startsWith(OFFLINE_URL)) {
            webView.evaluateJavascript(
                "(function(){try{return !!(window.__ppOfflineBack&&window.__ppOfflineBack());}catch(e){return false;}})()",
                new android.webkit.ValueCallback<String>() {
                    @Override public void onReceiveValue(String v) {
                        if ("true".equals(v)) return;
                        if (webView.canGoBack()) webView.goBack(); else ppExitToast();
                    }
                });
        } else if (webView.canGoBack()) {
            webView.goBack();
        } else {
            webView.evaluateJavascript(
                "(function(){try{return !!(window.__ppRunFallbacks&&window.__ppRunFallbacks());}catch(e){return false;}})()",
                new android.webkit.ValueCallback<String>() {
                    @Override public void onReceiveValue(String v) {
                        if (!"true".equals(v)) ppExitToast();
                    }
                });
        }
    }

    private boolean ppBatteryExempt() {
        try {
            android.os.PowerManager pm = (android.os.PowerManager) getSystemService(POWER_SERVICE);
            return pm != null && pm.isIgnoringBatteryOptimizations(getPackageName());
        } catch (Exception e) { return true; }
    }

    private void ppRequestBattery() {
        try {
            startActivity(new android.content.Intent(
                android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                android.net.Uri.parse("package:" + getPackageName())));
        } catch (Exception e) {
            try { startActivity(new android.content.Intent(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)); } catch (Exception e2) {}
        }
    }

    private void ppAskBatteryOnce() {
        try {
            android.content.SharedPreferences sp = getSharedPreferences("picha_prefs", MODE_PRIVATE);
            if (sp.getBoolean("battery_asked", false) || ppBatteryExempt()) return;
            sp.edit().putBoolean("battery_asked", true).apply();
            ppRequestBattery();
        } catch (Exception e) {}
    }

    private void ppToggleBattery() {
        if (ppBatteryExempt()) {
            try { startActivity(new android.content.Intent(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)); } catch (Exception e) {}
        } else {
            ppRequestBattery();
        }
    }

    private void ppExitToast() {
        {
            long now = System.currentTimeMillis();
            if (now - ppLastBack < 2000) {
                if (ppBackToast != null) ppBackToast.cancel();
                super.onBackPressed();
            } else {
                ppLastBack = now;
                ppBackToast = android.widget.Toast.makeText(this, "Press again to exit", android.widget.Toast.LENGTH_SHORT);
                ppBackToast.show();
            }
        }
    }
}
