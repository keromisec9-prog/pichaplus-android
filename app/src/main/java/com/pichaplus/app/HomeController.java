package com.pichaplus.app;

import android.app.Activity;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LightingColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.os.Parcelable;
import android.os.SystemClock;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.TextureView;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.animation.Animation;
import android.view.animation.LinearInterpolator;
import android.view.animation.RotateAnimation;
import android.webkit.JavascriptInterface;
import android.webkit.WebView;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.core.graphics.PathParser;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.bumptech.glide.Glide;
import com.bumptech.glide.RequestBuilder;
import com.bumptech.glide.request.target.CustomTarget;
import com.bumptech.glide.request.transition.Transition;
import java.util.ArrayList;
import java.util.HashSet;
import org.json.JSONArray;
import org.json.JSONObject;

public class HomeController {
    private static final String VOL_ON = "M3 9v6h4l5 5V4L7 9H3zm13.5 3c0-1.77-1.02-3.29-2.5-4.03v8.05c1.48-.73 2.5-2.25 2.5-4.02zM14 3.23v2.06c2.89.86 5 3.54 5 6.71s-2.11 5.85-5 6.71v2.06c4.01-.91 7-4.49 7-8.77s-2.99-7.86-7-8.77z";
    private static final String VOL_OFF = "M16.5 12c0-1.77-1.02-3.29-2.5-4.03v2.21l2.45 2.45c.03-.2.05-.41.05-.63zm2.5 0c0 .94-.2 1.82-.54 2.64l1.51 1.51C20.63 14.91 21 13.5 21 12c0-4.28-2.99-7.86-7-8.77v2.06c2.89.86 5 3.54 5 6.71zM4.27 3L3 4.27 7.73 9H3v6h4l5 5v-6.73l4.25 4.25c-.67.52-1.42.93-2.25 1.18v2.06c1.38-.31 2.63-.95 3.69-1.81L19.73 21 21 19.73l-9-9L4.27 3zM12 4L9.91 6.09 12 8.18V4z";

    private final Activity act;
    private final WebView web;
    private HomeRv rv;
    private PtrView ptr;
    private Adapter ad;
    private final ArrayList<Item> items = new ArrayList<Item>();
    private final RecyclerView.RecycledViewPool pool = new RecyclerView.RecycledViewPool();
    private final Typeface[] inter = new Typeface[4];
    private Typeface bebas, msym;
    private boolean fontsDone = false;
    private final Handler hd = new Handler(Looper.getMainLooper());
    private volatile long lastAlive = 0;
    private long lastScrollAt = 0;
    private boolean ptrOn = true, navHidden = false, errShown = false, busyPtr = false;

    private androidx.media3.exoplayer.ExoPlayer pv;
    private TextureView pvTex;
    private FrameLayout pvBtn;
    private PV pvIcon;
    private CardVH pvHolder;
    private String pvPending = "", pvPid = "", candId = "";
    private boolean pvMuted = true;
    private long pvStartAt, pvReqAt, candSince;
    private final HashSet<String> played = new HashSet<String>();

    private static class Item {
        String k = "", id = "", hsig = "";
        float h, gap;
        boolean more;
        JSONArray bx;
        JSONObject rp, hs;
        ArrayList<JSONObject> cards = new ArrayList<JSONObject>();
        ArrayList<String> csig = new ArrayList<String>();
        Parcelable state;
        CardAdapter ca;
        Item(JSONObject o) throws Exception {
            k = o.optString("k"); id = o.optString("id");
            h = (float) o.optDouble("h", 0); gap = (float) o.optDouble("gap", 0);
            more = o.optInt("m") == 1;
            bx = o.optJSONArray("bx"); if (bx == null) bx = new JSONArray();
            rp = o.optJSONObject("rp"); hs = o.optJSONObject("hs");
            JSONArray ca2 = o.optJSONArray("cards");
            if (ca2 != null) for (int i = 0; i < ca2.length(); i++) { JSONObject c = ca2.getJSONObject(i); cards.add(c); csig.add(c.toString()); }
            hsig = bx.toString() + String.valueOf(rp) + String.valueOf(hs) + h + "|" + gap;
        }
    }

    public HomeController(Activity a, WebView w) { act = a; web = w; }

    private float dp(double v) { return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, (float) v, act.getResources().getDisplayMetrics()); }
    private int px(double v) { return Math.round(dp(v)); }
    private void js(final String code) {
        web.post(new Runnable() { @Override public void run() { try { web.evaluateJavascript(code, null); } catch (Throwable t) { } } });
    }
    private void fail(final String why) {
        js("window._ppHm&&_ppHm.fail()");
        act.runOnUiThread(new Runnable() { @Override public void run() {
            doHide();
            if (!errShown) { errShown = true; try { Toast.makeText(act, "Native Home off: " + why, Toast.LENGTH_LONG).show(); } catch (Throwable t) { } }
        } });
    }

    private void fonts() {
        if (fontsDone) return;
        fontsDone = true;
        String[] n = {"inter_300", "inter_400", "inter_500", "inter_600"};
        for (int i = 0; i < 4; i++) {
            try { inter[i] = Typeface.createFromAsset(act.getAssets(), "fonts/" + n[i] + ".ttf"); } catch (Throwable t) { inter[i] = Typeface.DEFAULT; }
        }
        try { bebas = Typeface.createFromAsset(act.getAssets(), "fonts/bebas_neue_400.ttf"); } catch (Throwable t) { bebas = Typeface.DEFAULT_BOLD; }
        try { msym = Typeface.createFromAsset(act.getAssets(), "fonts/ms_rounded.ttf"); } catch (Throwable t) { msym = null; }
    }
    private Typeface tf(int w, int ff) {
        if (ff == 1) return bebas;
        return inter[w <= 350 ? 0 : w <= 450 ? 1 : w <= 550 ? 2 : 3];
    }

    @JavascriptInterface public boolean available() { return true; }
    @JavascriptInterface public int version() { return 3; }
    @JavascriptInterface public void alive() { lastAlive = SystemClock.uptimeMillis(); }

    @JavascriptInterface public void data(final String json) {
        try {
            final JSONObject o = new JSONObject(json);
            act.runOnUiThread(new Runnable() { @Override public void run() { try { applyData(o); } catch (Throwable t) { fail("data " + t); } } });
        } catch (Throwable t) { fail("json " + t); }
    }

    @JavascriptInterface public void show(final float top, final float h, final int color) {
        act.runOnUiThread(new Runnable() { @Override public void run() {
            try {
                ensure();
                lastAlive = SystemClock.uptimeMillis();
                FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) rv.getLayoutParams();
                lp.topMargin = px(top); lp.height = px(h); navPx = px(color); rv.setClipToPadding(false); rv.setPadding(rv.getPaddingLeft(), rv.getPaddingTop(), rv.getPaddingRight(), Math.max(rv.getPaddingBottom(), navPx)); navShow = navHidden ? 0f : 1f; rv.post(new Runnable() { @Override public void run() { applyNavClip(); } });
                rv.setLayoutParams(lp);
                if (rv.getVisibility() != View.VISIBLE) {
                    rv.animate().cancel(); rv.setAlpha(0f); rv.setVisibility(View.VISIBLE); rv.animate().alpha(1f).setStartDelay(90).setDuration(140).start();
                    hd.removeCallbacks(watch); hd.postDelayed(watch, 700); hd.postDelayed(skelOff, 260);
                    hd.removeCallbacks(pvTick); hd.postDelayed(pvTick, 500);
                }
            } catch (Throwable t) { fail("show " + t); }
        } });
    }

    @JavascriptInterface public void toast(final String m) { act.runOnUiThread(new Runnable() { @Override public void run() { try { android.widget.Toast.makeText(act, m, android.widget.Toast.LENGTH_SHORT).show(); } catch (Throwable t) { } } }); }

    @JavascriptInterface public void scrollToRow(final String id) {
        act.runOnUiThread(new Runnable() { @Override public void run() {
            try {
                int i = rowIndex(id);
                if (i < 0 || rv == null) return;
                androidx.recyclerview.widget.LinearSmoothScroller s = new androidx.recyclerview.widget.LinearSmoothScroller(act) {
                    @Override protected int getVerticalSnapPreference() { return SNAP_TO_START; }
                };
                s.setTargetPosition(i);
                rv.getLayoutManager().startSmoothScroll(s);
            } catch (Throwable t) { }
        } });
    }

    @JavascriptInterface public void refreshDone() { act.runOnUiThread(new Runnable() { @Override public void run() { busyPtr = false; hidePtr(); } }); }

    private FrameLayout menuView;
    private void menuClose() {
        if (menuView != null) { try { ((ViewGroup) menuView.getParent()).removeView(menuView); } catch (Throwable t) { } menuView = null; }
    }
    boolean closeMenuIfOpen() { if (menuView == null) return false; menuClose(); return true; }
    @JavascriptInterface public void menuHide() { act.runOnUiThread(new Runnable() { @Override public void run() { menuClose(); } }); }
    @JavascriptInterface public void menu(final String json) {
        act.runOnUiThread(new Runnable() { @Override public void run() {
            if (menuView != null) { menuClose(); return; }
            try {
                final boolean useRoot = (rv == null || !(rv.getParent() instanceof FrameLayout) || rv.getVisibility() != View.VISIBLE);
                final ViewGroup rootV = (ViewGroup) act.findViewById(android.R.id.content);
                if (useRoot && rootV == null) { js("window._ppMenuFail&&_ppMenuFail()"); return; }
                JSONObject o = new JSONObject(json);
                JSONArray bx = o.getJSONArray("bx");
                ViewGroup.MarginLayoutParams m = useRoot ? null : (ViewGroup.MarginLayoutParams) rv.getLayoutParams();
                FrameLayout scrim = new FrameLayout(act);
                scrim.setClickable(true);
                scrim.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { menuClose(); } });
                FrameLayout card = new FrameLayout(act);
                card.setClickable(true);
                for (int i = 0; i < bx.length(); i++) {
                    JSONObject b = bx.optJSONObject(i);
                    if (b == null) continue;
                    View v = makeBox(b);
                    if (b.has("mi")) {
                        final int mi = b.getInt("mi");
                        v.setClickable(true);
                        v.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View x) { menuClose(); js("window._ppMenuTap&&_ppMenuTap(" + mi + ")"); } });
                    }
                    card.addView(v, lpFor(b));
                }
                FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(px(o.optDouble("w")), px(o.optDouble("h")));
                clp.leftMargin = px(o.optDouble("x")); clp.topMargin = px(o.optDouble("y")) - (useRoot ? 0 : m.topMargin);
                scrim.addView(card, clp);
                FrameLayout.LayoutParams slp = new FrameLayout.LayoutParams(-1, useRoot ? -1 : m.height);
                slp.topMargin = useRoot ? 0 : m.topMargin;
                ((ViewGroup) (useRoot ? rootV : rv.getParent())).addView(scrim, slp);
                menuView = scrim;
            } catch (Throwable t) { menuView = null; js("window._ppMenuFail&&_ppMenuFail()"); }
        } });
    }

    private FrameLayout skelView; private android.animation.ValueAnimator skelAnim;
    private final Runnable skelOff = new Runnable() { @Override public void run() {
        hd.removeCallbacks(skelOff);
        if (skelAnim != null) { skelAnim.cancel(); skelAnim = null; }
        final FrameLayout v = skelView; skelView = null;
        if (v == null) return;
        v.animate().alpha(0f).setDuration(150).withEndAction(new Runnable() { @Override public void run() { try { ((ViewGroup) v.getParent()).removeView(v); } catch (Throwable t) { } } }).start();
    } };
    private void skelBlk(FrameLayout c, double x, double y, double w, double h, double r, boolean oval) {
        View v = new View(act);
        GradientDrawable d = new GradientDrawable(); d.setColor(0xFF262626);
        if (oval) d.setShape(GradientDrawable.OVAL); else d.setCornerRadius(dp(r));
        v.setBackground(d);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(px(w), px(h));
        lp.leftMargin = px(x); lp.topMargin = px(y); c.addView(v, lp);
    }
    private void skelShow() {
        try {
            if (skelView != null) return;
            ViewGroup root = (ViewGroup) act.findViewById(android.R.id.content);
            if (root == null) return;
            double W = act.getResources().getDisplayMetrics().widthPixels / act.getResources().getDisplayMetrics().density;
            FrameLayout bg = new FrameLayout(act); bg.setBackgroundColor(0xFF181818); bg.setClickable(true);
            final FrameLayout in = new FrameLayout(act);
            bg.addView(in, new FrameLayout.LayoutParams(-1, -1));
            skelBlk(in, 0, 0, W, 330, 0, false);
            skelBlk(in, 14, 26, 44, 44, 0, true);
            skelBlk(in, 16, 168, W * 0.55, 30, 6, false);
            skelBlk(in, 16, 204, W * 0.45, 14, 6, false);
            skelBlk(in, 16, 230, W - 32, 12, 6, false);
            skelBlk(in, 16, 249, (W - 32) * 0.9, 12, 6, false);
            skelBlk(in, 16, 268, (W - 32) * 0.6, 12, 6, false);
            skelBlk(in, 16, 292, 146, 40, 20, false);
            skelBlk(in, 173, 294, 38, 38, 0, true); skelBlk(in, 216, 294, 38, 38, 0, true); skelBlk(in, 259, 294, 38, 38, 0, true);
            skelBlk(in, 16, 380, 56, 14, 6, false); skelBlk(in, 86, 380, 90, 14, 6, false); skelBlk(in, W - 110, 380, 94, 14, 6, false);
            skelBlk(in, 16, 425, 107, 46, 10, false); skelBlk(in, 123, 425, 107, 46, 10, false);
            skelBlk(in, 16, 475, 107, 46, 10, false); skelBlk(in, 123, 475, 107, 46, 10, false);
            skelBlk(in, 263, 421, 62, 62, 0, true);
            skelBlk(in, 16, 645, 150, 22, 6, false);
            for (int i = 0; i < 4; i++) skelBlk(in, 16 + i * 97, 678, 89, 140, 6, false);
            skelView = bg;
            root.addView(bg, new FrameLayout.LayoutParams(-1, -1));
            skelAnim = android.animation.ValueAnimator.ofFloat(0.55f, 1f);
            skelAnim.setDuration(700); skelAnim.setRepeatCount(android.animation.ValueAnimator.INFINITE); skelAnim.setRepeatMode(android.animation.ValueAnimator.REVERSE);
            skelAnim.addUpdateListener(new android.animation.ValueAnimator.AnimatorUpdateListener() {
                @Override public void onAnimationUpdate(android.animation.ValueAnimator va) { in.setAlpha((Float) va.getAnimatedValue()); }
            });
            skelAnim.start();
            hd.removeCallbacks(skelOff); hd.postDelayed(skelOff, 4000);
        } catch (Throwable t) { skelView = null; }
    }
    @JavascriptInterface public void skelHide() { act.runOnUiThread(skelOff); }

    private void skelMount(FrameLayout bg, final FrameLayout in, int topDp, int botDp) {
        ViewGroup root = (ViewGroup) act.findViewById(android.R.id.content);
        if (root == null) return;
        skelView = bg;
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-1, -1);
        lp.topMargin = px(topDp); lp.bottomMargin = px(botDp);
        root.addView(bg, lp);
        skelAnim = android.animation.ValueAnimator.ofFloat(0.55f, 1f);
        skelAnim.setDuration(700); skelAnim.setRepeatCount(android.animation.ValueAnimator.INFINITE); skelAnim.setRepeatMode(android.animation.ValueAnimator.REVERSE);
        skelAnim.addUpdateListener(new android.animation.ValueAnimator.AnimatorUpdateListener() {
            @Override public void onAnimationUpdate(android.animation.ValueAnimator va) { in.setAlpha((Float) va.getAnimatedValue()); }
        });
        skelAnim.start();
        hd.removeCallbacks(skelOff); hd.postDelayed(skelOff, 4000);
    }
    private boolean skelPending = false;
    public void splashGone() {
        act.runOnUiThread(new Runnable() { @Override public void run() {
            if (!skelPending) return;
            skelPending = false;
            final long t0 = SystemClock.uptimeMillis();
            final Runnable[] poll = new Runnable[1];
            poll[0] = new Runnable() { @Override public void run() {
                if (SystemClock.uptimeMillis() - t0 > 30000) { skelOff.run(); return; }
                try {
                    web.evaluateJavascript("(function(){try{return !!document.querySelector('#main .card:not(.skeleton-card)')}catch(e){return false}})()",
                        new android.webkit.ValueCallback<String>() { @Override public void onReceiveValue(String v) {
                            if ("true".equals(v)) { skelOff.run(); return; }
                            if (skelView == null) skelHome();
                            else { hd.removeCallbacks(skelOff); hd.postDelayed(skelOff, 4000); }
                            hd.postDelayed(poll[0], 150);
                        } });
                } catch (Throwable t) { }
            } };
            hd.post(poll[0]);
        } });
    }
    @JavascriptInterface public void skelHome() {
        act.runOnUiThread(new Runnable() { @Override public void run() {
            try {
                if (skelView != null) return;
                if (act instanceof MainActivity && ((MainActivity) act).ppSplashUp()) { skelPending = true; return; }
                double W = act.getResources().getDisplayMetrics().widthPixels / act.getResources().getDisplayMetrics().density;
                FrameLayout bg = new FrameLayout(act); bg.setBackgroundColor(0xFF0B0B0B); bg.setClickable(true);
                FrameLayout in = new FrameLayout(act);
                bg.addView(in, new FrameLayout.LayoutParams(-1, -1));
                skelBlk(in, 0, 37, W, 344, 0, false);
                skelBlk(in, 16, 160, W * 0.6, 34, 6, false);
                skelBlk(in, 16, 205, W * 0.4, 14, 6, false);
                skelBlk(in, 16, 235, W - 32, 12, 6, false);
                skelBlk(in, 16, 254, (W - 32) * 0.7, 12, 6, false);
                skelBlk(in, 14, 309, 112, 41, 8, false);
                skelBlk(in, 140, 309, 148, 41, 8, false);
                skelBlk(in, 16, 410, 160, 20, 6, false);
                for (int i = 0; i < 3; i++) skelBlk(in, 11 + i * 116.5, 434, 110, 165, 6, false);
                skelMount(bg, in, 60, 58);
            } catch (Throwable t) { skelView = null; }
        } });
    }
    @JavascriptInterface public void skelInfo() {
        act.runOnUiThread(new Runnable() { @Override public void run() {
            try {
                if (skelView != null) return;
                android.util.DisplayMetrics dm = act.getResources().getDisplayMetrics();
                double W = dm.widthPixels / dm.density, H = dm.heightPixels / dm.density;
                FrameLayout bg = new FrameLayout(act); bg.setBackgroundColor(0xFF181818); bg.setClickable(true);
                FrameLayout in = new FrameLayout(act);
                bg.addView(in, new FrameLayout.LayoutParams(-1, -1));
                skelBlk(in, 0, 0, W, H * 0.5, 0, false);
                skelBlk(in, 12, 12, 42, 42, 0, true);
                skelBlk(in, 16, 160, W * 0.6, 34, 6, false);
                skelBlk(in, 16, 206, W * 0.45, 14, 6, false);
                skelBlk(in, 16, 234, W - 32, 13, 6, false);
                skelBlk(in, 16, 253, (W - 32) * 0.85, 13, 6, false);
                skelBlk(in, 16, 272, (W - 32) * 0.55, 13, 6, false);
                skelBlk(in, 16, 330, 150, 40, 20, false);
                skelBlk(in, 190, 330, 40, 40, 0, true); skelBlk(in, 250, 330, 40, 40, 0, true); skelBlk(in, 305, 330, 40, 40, 0, true);
                skelBlk(in, 16, 416, 70, 18, 6, false); skelBlk(in, 100, 416, 90, 18, 6, false); skelBlk(in, W - 110, 416, 94, 18, 6, false);
                double bw = (W - 40) / 2;
                skelBlk(in, 16, 466, bw, 46, 10, false); skelBlk(in, 24 + bw, 466, bw, 46, 10, false);
                skelBlk(in, 16, 516, bw, 46, 10, false); skelBlk(in, 24 + bw, 516, bw, 46, 10, false);
                skelBlk(in, 16, 600, bw, 40, 20, false); skelBlk(in, 24 + bw, 600, bw, 40, 20, false);
                skelBlk(in, 16, 672, 190, 22, 6, false);
                for (int i = 0; i < 4; i++) skelBlk(in, 16 + i * 98, 706, 90, 135, 6, false);
                skelMount(bg, in, 0, 0);
            } catch (Throwable t) { skelView = null; }
        } });
    }
    @JavascriptInterface public void skelSeries() {
        act.runOnUiThread(new Runnable() { @Override public void run() {
            try {
                if (skelView != null) return;
                android.util.DisplayMetrics dm = act.getResources().getDisplayMetrics();
                double W = dm.widthPixels / dm.density, H = dm.heightPixels / dm.density;
                FrameLayout bg = new FrameLayout(act); bg.setBackgroundColor(0xFF181818); bg.setClickable(true);
                FrameLayout in = new FrameLayout(act);
                bg.addView(in, new FrameLayout.LayoutParams(-1, -1));
                skelBlk(in, 0, 0, W, H * 0.5, 0, false);
                skelBlk(in, 12, 12, 42, 42, 0, true);
                double y = H * 0.5 - 40;
                skelBlk(in, 16, y, W * 0.6, 32, 6, false);
                skelBlk(in, 16, y + 44, W * 0.5, 13, 6, false);
                skelBlk(in, 16, y + 70, W - 32, 13, 6, false);
                skelBlk(in, 16, y + 89, (W - 32) * 0.7, 13, 6, false);
                skelBlk(in, 16, y + 124, 100, 14, 6, false);
                for (int i = 0; i < 5; i++) {
                    double ry = y + 152 + i * 78;
                    if (ry + 70 > H) break;
                    skelBlk(in, 16, ry, 125, 70, 8, false);
                    skelBlk(in, 152, ry + 10, (W - 168) * 0.7, 14, 6, false);
                    skelBlk(in, 152, ry + 36, (W - 168) * 0.45, 12, 6, false);
                }
                skelMount(bg, in, 0, 0);
            } catch (Throwable t) { skelView = null; }
        } });
    }
    @JavascriptInterface public void skelFeed(final float top, final float bot) {
        act.runOnUiThread(new Runnable() { @Override public void run() {
            try {
                if (skelView != null) return;
                android.util.DisplayMetrics dm = act.getResources().getDisplayMetrics();
                double W = dm.widthPixels / dm.density, H = dm.heightPixels / dm.density - top - bot;
                FrameLayout bg = new FrameLayout(act); bg.setBackgroundColor(0xFF0F0F0F); bg.setClickable(true);
                FrameLayout in = new FrameLayout(act);
                bg.addView(in, new FrameLayout.LayoutParams(-1, -1));
                skelBlk(in, W * 0.2, 14, 80, 22, 6, false); skelBlk(in, W * 0.6, 14, 80, 22, 6, false);
                skelBlk(in, 12, 58, 46, 36, 18, false); skelBlk(in, 66, 58, 82, 36, 18, false);
                skelBlk(in, 156, 58, 76, 36, 18, false); skelBlk(in, 240, 58, 90, 36, 18, false);
                double th = (W - 24) * 0.5625, y = 108;
                for (int i = 0; i < 3 && y < H; i++) {
                    skelBlk(in, 12, y, W - 24, th, 14, false);
                    skelBlk(in, 12, y + th + 12, 38, 38, 0, true);
                    skelBlk(in, 62, y + th + 14, (W - 24) * 0.6, 16, 6, false);
                    skelBlk(in, 62, y + th + 38, (W - 24) * 0.35, 12, 6, false);
                    y += th + 76;
                }
                skelMount(bg, in, (int) top, (int) bot);
            } catch (Throwable t) { skelView = null; }
        } });
    }
    @JavascriptInterface public void skelCat() {
        act.runOnUiThread(new Runnable() { @Override public void run() {
            try {
                if (skelView != null) return;
                FrameLayout bg = new FrameLayout(act); bg.setBackgroundColor(0xFF141414); bg.setClickable(true);
                FrameLayout in = new FrameLayout(act);
                bg.addView(in, new FrameLayout.LayoutParams(-1, -1));
                skelBlk(in, 14, 9, 41, 41, 0, true);
                skelBlk(in, 70, 18, 160, 22, 6, false);
                skelBlk(in, 231, 17, 75, 28, 14, false);
                for (int r = 0; r < 4; r++) for (int c = 0; c < 3; c++) skelBlk(in, 11 + c * 115, 76 + r * 169, 107, 161, 8, false);
                skelMount(bg, in, 0, 0);
            } catch (Throwable t) { skelView = null; }
        } });
    }

    @JavascriptInterface public void hide() {
        act.runOnUiThread(new Runnable() { @Override public void run() { doHide(); } });
    }

    @JavascriptInterface public void top() {
        act.runOnUiThread(new Runnable() { @Override public void run() {
            if (rv == null) return;
            LinearLayoutManager lm = (LinearLayoutManager) rv.getLayoutManager();
            if (lm.findFirstVisibleItemPosition() > 6) rv.scrollToPosition(6);
            rv.smoothScrollToPosition(0);
        } });
    }

    @JavascriptInterface public void prevPlay(final String id, final String url, final int muted) {
        act.runOnUiThread(new Runnable() { @Override public void run() {
            try { if (!id.equals(pvPending)) return; pvPending = ""; pvBegin(id, url, muted == 1); } catch (Throwable t) { pvStop(); }
        } });
    }
    @JavascriptInterface public void prevFail(final String id, final int retry) {
        act.runOnUiThread(new Runnable() { @Override public void run() {
            if (id.equals(pvPending)) { pvPending = ""; if (retry == 1) played.remove(id); }
        } });
    }
    @JavascriptInterface public void prevMuted(final int m) {
        act.runOnUiThread(new Runnable() { @Override public void run() {
            pvMuted = m == 1;
            if (pv != null) pv.setVolume(pvMuted ? 0f : 1f);
            pvIconSet();
        } });
    }

    private final Runnable watch = new Runnable() { @Override public void run() {
        if (rv == null || rv.getVisibility() != View.VISIBLE) return;
        if (SystemClock.uptimeMillis() - lastAlive > 2000) { doHide(); js("window._ppHm&&_ppHm.gone&&_ppHm.gone()"); return; }
        hd.postDelayed(this, 700);
    } };
    private final Runnable pvTick = new Runnable() { @Override public void run() {
        pvCheck();
        if (rv != null && rv.getVisibility() == View.VISIBLE) hd.postDelayed(this, 350);
    } };

    private void doHide() { menuClose();
        hd.removeCallbacks(watch); hd.removeCallbacks(pvTick);
        pvStop(); busyPtr = false;
        if (ptr != null) { ptr.animate().cancel(); ptr.spin(false); ptr.setVisibility(View.GONE); }
        if (rv != null) { rv.animate().cancel(); rv.setAlpha(1f); if (navAnim != null) navAnim.cancel(); navShow = 1f; rv.setClipBounds(null); rv.setVisibility(View.GONE); }
        if (navHidden) { navHidden = false; js("window._ppNavHome2&&_ppNavHome2(0)"); }
    }

    private void ensure() {
        if (rv != null) return;
        fonts();
        rv = new HomeRv(act);
        rv.setLayoutManager(new LinearLayoutManager(act));
        rv.setOverScrollMode(View.OVER_SCROLL_NEVER);
        rv.setItemAnimator(null);
        rv.setItemViewCacheSize(6);
        try { pool.setMaxRecycledViews(0, 40); } catch (Throwable t) { }
        rv.setClipToPadding(false);
        rv.setTag("ppHomeRv");
        ad = new Adapter();
        rv.setAdapter(ad);
        rv.setVisibility(View.GONE);
        ViewGroup par = (ViewGroup) web.getParent();
        par.addView(rv, par.indexOfChild(web) + 1, new FrameLayout.LayoutParams(-1, px(300)));
        ptr = new PtrView(act);
        ptr.setTag("ppHomePtr");
        ptr.setVisibility(View.GONE);
        FrameLayout.LayoutParams pl = new FrameLayout.LayoutParams(px(44), px(44));
        pl.gravity = Gravity.TOP | Gravity.START;
        par.addView(ptr, par.indexOfChild(rv) + 1, pl);
        rv.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override public void onScrolled(RecyclerView r, int dx, int dy) {
                lastScrollAt = SystemClock.uptimeMillis();
                float d = r.getResources().getDisplayMetrics().density;
                boolean hide;
                if (!r.canScrollVertically(-1)) hide = false;
                else if (dy >= 3 * d) hide = true;
                else if (dy <= -3 * d) hide = false;
                else return;
                if (hide != navHidden) { navHidden = hide; animNav(!hide); js("window._ppNavHome2&&_ppNavHome2(" + (hide ? 1 : 0) + ")"); }
            }
        });
    }

    private int navPx = 0; private float navShow = 1f; private android.animation.ValueAnimator navAnim;
    private void applyNavClip() {
        if (rv == null) return;
        int cw = rv.getWidth(), ch = rv.getHeight();
        if (navPx <= 0 || cw <= 0 || ch <= 0) { rv.setClipBounds(null); return; }
        rv.setClipBounds(new android.graphics.Rect(0, 0, cw, Math.round(ch - navPx * navShow)));
    }
    private void animNav(boolean showNav) {
        if (rv == null || navPx <= 0) return;
        if (navAnim != null) navAnim.cancel();
        navAnim = android.animation.ValueAnimator.ofFloat(navShow, showNav ? 1f : 0f);
        navAnim.setDuration(200);
        navAnim.setInterpolator(new android.view.animation.DecelerateInterpolator(1.4f));
        navAnim.addUpdateListener(new android.animation.ValueAnimator.AnimatorUpdateListener() {
            @Override public void onAnimationUpdate(android.animation.ValueAnimator va) { navShow = (Float) va.getAnimatedValue(); applyNavClip(); }
        });
        navAnim.start();
    }
    private void applyData(JSONObject o) throws Exception {
        ensure();
        ptrOn = o.optInt("ptr", 1) == 1;
        JSONArray ia = o.getJSONArray("items");
        ArrayList<Item> ni = new ArrayList<Item>();
        ArrayList<Integer> changed = new ArrayList<Integer>();
        boolean structure = ia.length() != items.size();
        for (int i = 0; i < ia.length(); i++) {
            Item n = new Item(ia.getJSONObject(i));
            Item old = null;
            if (i < items.size() && items.get(i).id.equals(n.id) && items.get(i).k.equals(n.k)) old = items.get(i); else structure = true;
            if (old == null) {
                for (Item x : items) { if (x.id.equals(n.id) && x.k.equals(n.k)) { n.state = x.state; break; } }
                ni.add(n); continue;
            }
            if (!old.hsig.equals(n.hsig)) { n.state = old.state; ni.add(n); changed.add(i); continue; }
            old.more = n.more;
            int on = old.csig.size(), nn = n.csig.size();
            boolean prefix = nn >= on;
            for (int k = 0; prefix && k < on; k++) if (!old.csig.get(k).equals(n.csig.get(k))) prefix = false;
            if (prefix && nn == on) { ni.add(old); continue; }
            old.cards = n.cards; old.csig = n.csig;
            if (prefix && old.ca != null) old.ca.notifyItemRangeInserted(on, nn - on);
            else { old.state = null; if (old.ca != null) old.ca.notifyDataSetChanged(); }
            ni.add(old);
        }
        final ArrayList<Item> oldL = new ArrayList<Item>(items);
        final ArrayList<Item> newL = new ArrayList<Item>(ni);
        items.clear(); items.addAll(ni);
        try {
            if (rv != null && rv.getItemAnimator() instanceof androidx.recyclerview.widget.SimpleItemAnimator)
                ((androidx.recyclerview.widget.SimpleItemAnimator) rv.getItemAnimator()).setSupportsChangeAnimations(false);
        } catch (Throwable t) { }
        if (structure) {
            androidx.recyclerview.widget.DiffUtil.calculateDiff(new androidx.recyclerview.widget.DiffUtil.Callback() {
                @Override public int getOldListSize() { return oldL.size(); }
                @Override public int getNewListSize() { return newL.size(); }
                @Override public boolean areItemsTheSame(int o, int n) { return oldL.get(o).id.equals(newL.get(n).id) && oldL.get(o).k.equals(newL.get(n).k); }
                @Override public boolean areContentsTheSame(int o, int n) {
                    Item x = oldL.get(o), y = newL.get(n);
                    return x == y || (x.hsig.equals(y.hsig) && x.csig.equals(y.csig));
                }
            }).dispatchUpdatesTo(ad);
        } else for (Integer p : changed) ad.notifyItemChanged(p);
    }

    private int rowIndex(String id) {
        for (int i = 0; i < items.size(); i++) if (id.equals(items.get(i).id)) return i;
        return -1;
    }

    private GradientDrawable.Orientation ori(int a) {
        switch (a) {
            case 0: return GradientDrawable.Orientation.BOTTOM_TOP;
            case 45: return GradientDrawable.Orientation.BL_TR;
            case 90: return GradientDrawable.Orientation.LEFT_RIGHT;
            case 135: return GradientDrawable.Orientation.TL_BR;
            case 180: return GradientDrawable.Orientation.TOP_BOTTOM;
            case 225: return GradientDrawable.Orientation.TR_BL;
            case 270: return GradientDrawable.Orientation.RIGHT_LEFT;
            case 315: return GradientDrawable.Orientation.BR_TL;
            default: return GradientDrawable.Orientation.LEFT_RIGHT;
        }
    }

    private static String glyph(String n) {
        if ("arrow_forward".equals(n)) return "M12 4l-1.41 1.41L16.17 11H4v2h12.17l-5.58 5.59L12 20l8-8z";
        if ("lock".equals(n)) return "M18 8h-1V6c0-2.76-2.24-5-5-5S7 3.24 7 6v2H6c-1.1 0-2 .9-2 2v10c0 1.1.9 2 2 2h12c1.1 0 2-.9 2-2V10c0-1.1-.9-2-2-2zm-6 9c-1.1 0-2-.9-2-2s.9-2 2-2 2 .9 2 2-.9 2-2 2zm3.1-9H8.9V6c0-1.71 1.39-3.1 3.1-3.1 1.71 0 3.1 1.39 3.1 3.1v2z";
        return null;
    }

    private class PV extends View {
        final ArrayList<Path> ps = new ArrayList<Path>();
        float vb = 24f, sw = 0f; int fill = 0, stroke = 0;
        final Paint pf = new Paint(Paint.ANTI_ALIAS_FLAG), pk = new Paint(Paint.ANTI_ALIAS_FLAG);
        PV(Context c) { super(c); }
        @Override protected void onDraw(Canvas c) {
            float s = getWidth() / vb;
            c.scale(s, s);
            if (fill != 0) { pf.setStyle(Paint.Style.FILL); pf.setColor(fill); for (Path p : ps) c.drawPath(p, pf); }
            if (stroke != 0 && sw > 0) { pk.setStyle(Paint.Style.STROKE); pk.setColor(stroke); pk.setStrokeWidth(sw); for (Path p : ps) c.drawPath(p, pk); }
        }
    }

    private class Ov extends View {
        final Paint p1 = new Paint(), p2 = new Paint();
        Ov(Context c) { super(c); }
        @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
            p1.setShader(new LinearGradient(0, 0, w, 0, new int[]{0xF20F0F0F, 0x990F0F0F, 0x1A0F0F0F, 0x000F0F0F}, new float[]{0f, .4f, .7f, 1f}, Shader.TileMode.CLAMP));
            p2.setShader(new LinearGradient(0, h, 0, 0, new int[]{0xFF0F0F0F, 0x660F0F0F, 0x000F0F0F}, new float[]{0f, .3f, .6f}, Shader.TileMode.CLAMP));
        }
        @Override protected void onDraw(Canvas c) { c.drawRect(0, 0, getWidth(), getHeight(), p1); c.drawRect(0, 0, getWidth(), getHeight(), p2); }
    }

    private class PtrView extends View {
        final Paint pb = new Paint(Paint.ANTI_ALIAS_FLAG), pt = new Paint(Paint.ANTI_ALIAS_FLAG), pr = new Paint(Paint.ANTI_ALIAS_FLAG), pa = new Paint(Paint.ANTI_ALIAS_FLAG);
        final Path arrow = PathParser.createPathFromPathData("M12 5v14M6 13l6 6 6-6");
        float prog = 0f; boolean rdy = false, spinning = false; float rot = 0f; android.animation.ValueAnimator rotAnim;
        PtrView(Context c) {
            super(c);
            pb.setColor(0xFF1C1C1C);
            pt.setStyle(Paint.Style.STROKE); pt.setStrokeWidth(dp(3)); pt.setColor(0xFF3A3A3A);
            pr.setStyle(Paint.Style.STROKE); pr.setStrokeWidth(dp(3)); pr.setStrokeCap(Paint.Cap.ROUND);
            pa.setStyle(Paint.Style.STROKE); pa.setStrokeWidth(2.5f); pa.setStrokeCap(Paint.Cap.ROUND); pa.setStrokeJoin(Paint.Join.ROUND); pa.setColor(0xFFFFFFFF);
            setElevation(dp(6));
            setOutlineProvider(new ViewOutlineProvider() { @Override public void getOutline(View v, Outline o) { o.setOval(0, 0, v.getWidth(), v.getHeight()); } });
        }
        void setPull(float p) {
            prog = Math.min(1f, p / 80f); rdy = prog >= 1f;
            float s = 0.7f + 0.3f * prog;
            setScaleX(s); setScaleY(s);
            setTranslationY(dp(46 + p)); setTranslationX((getParent() instanceof View ? ((View) getParent()).getWidth() : 0) / 2f - px(44) / 2f);
            setAlpha(p > 2f ? 1f : 0f);
            invalidate();
        }
        void spin(boolean on) {
            spinning = on;
            if (rotAnim != null) { rotAnim.cancel(); rotAnim = null; }
            rot = 0f;
            if (on) {
                rotAnim = android.animation.ValueAnimator.ofFloat(0f, 360f);
                rotAnim.setDuration(800); rotAnim.setRepeatCount(android.animation.ValueAnimator.INFINITE);
                rotAnim.setInterpolator(new android.view.animation.LinearInterpolator());
                rotAnim.addUpdateListener(new android.animation.ValueAnimator.AnimatorUpdateListener() {
                    @Override public void onAnimationUpdate(android.animation.ValueAnimator va) { rot = (Float) va.getAnimatedValue(); invalidate(); }
                });
                rotAnim.start();
            }
            invalidate();
        }
        @Override protected void onDraw(Canvas cv) {
            float w = getWidth(), c = w / 2f, d = getResources().getDisplayMetrics().density, r = 17 * d;
            cv.drawCircle(c, c, c, pb);
            cv.drawCircle(c, c, r, pt);
            pr.setColor(rdy ? 0xFFF0C030 : 0xFFFFFFFF);
            RectF rf = new RectF(c - r, c - r, c + r, c + r);
            if (spinning) { cv.drawArc(rf, -90f + rot, 270f, false, pr); return; }
            cv.drawArc(rf, -90f, 360f * prog, false, pr);
            cv.save();
            cv.translate(c - 9 * d, c - 9 * d);
            cv.scale(18 * d / 24f, 18 * d / 24f);
            if (rdy) cv.rotate(180f, 12f, 12f);
            cv.drawPath(arrow, pa);
            cv.restore();
        }
    }

    private void hidePtr() { if (rv != null) rv.animate().alpha(1f).setDuration(350).start();
        if (ptr == null) return;
        ptr.animate().cancel();
        ptr.animate().alpha(0f).setDuration(200).withEndAction(new Runnable() { @Override public void run() { ptr.spin(false); ptr.setVisibility(View.GONE); } }).start();
    }

    private class HomeRv extends RecyclerView {
        float x0, y0;
        boolean armed, pulling, fwd, fwdOk;
        MotionEvent down;
        HomeRv(Context c) { super(c); }

        private boolean inRow(float x, float y) {
            View ch = findChildViewUnder(x, y);
            if (ch == null) return false;
            RecyclerView.ViewHolder vh = getChildViewHolder(ch);
            float ly = y - ch.getTop();
            if (vh instanceof RowVH) { View in = ((RowVH) vh).inner; return in.getParent() != null && ly >= in.getTop() && ly <= in.getBottom(); }
            if (vh instanceof PlainVH) { View sv = ((PlainVH) vh).hsv; return sv != null && ly >= sv.getTop() && ly <= sv.getBottom(); }
            return false;
        }
        private void toWeb(MotionEvent e) {
            MotionEvent m = MotionEvent.obtain(e);
            m.offsetLocation(getLeft() - web.getLeft(), getTop() - web.getTop());
            try { web.dispatchTouchEvent(m); } catch (Throwable t) { }
            m.recycle();
        }
        private boolean navBlock = false;
        @Override public boolean dispatchTouchEvent(MotionEvent e) {
            int am = e.getActionMasked();
            if (am == MotionEvent.ACTION_DOWN) navBlock = navPx > 0 && e.getY() > getHeight() - navPx * navShow;
            if (navBlock) { if (am == MotionEvent.ACTION_UP || am == MotionEvent.ACTION_CANCEL) navBlock = false; return false; }
            return super.dispatchTouchEvent(e);
        }
        @Override public boolean onInterceptTouchEvent(MotionEvent e) {
            int a = e.getActionMasked();
            float d = getResources().getDisplayMetrics().density;
            if (a == MotionEvent.ACTION_DOWN) {
                if (down != null) { down.recycle(); down = null; }
                down = MotionEvent.obtain(e);
                x0 = e.getX(); y0 = e.getY();
                pulling = false; fwd = false;
                armed = ptrOn && ptr != null && !busyPtr && !canScrollVertically(-1);
                fwdOk = !inRow(x0, y0) && x0 > 24 * d && x0 < getWidth() - 24 * d;
            } else if (a == MotionEvent.ACTION_MOVE) {
                if (fwd || pulling) return true;
                float dx = e.getX() - x0, dy = e.getY() - y0;
                if (armed) {
                    if (dy < -6 * d || (Math.abs(dx) > 10 * d && Math.abs(dx) > Math.abs(dy) * 0.6f)) armed = false;
                    else if (dy > 40 * d) { pulling = true; ptr.spin(false); ptr.setPull(0f); ptr.setVisibility(View.VISIBLE); return true; }
                }
                if (fwdOk && Math.abs(dx) > 8 * d && Math.abs(dx) > Math.abs(dy) * 1.2f) {
                    fwd = true;
                    if (down != null) toWeb(down);
                    toWeb(e);
                    return true;
                }
            }
            return super.onInterceptTouchEvent(e);
        }
        @Override public boolean onTouchEvent(MotionEvent e) {
            int a = e.getActionMasked();
            if (a == MotionEvent.ACTION_MOVE && !fwd && !pulling && down != null) {
                float d0 = getResources().getDisplayMetrics().density;
                float mx = e.getX() - x0, my = e.getY() - y0;
                if (armed) {
                    if (my < -6 * d0 || (Math.abs(mx) > 10 * d0 && Math.abs(mx) > Math.abs(my) * 0.6f)) armed = false;
                    else if (my > 40 * d0) { pulling = true; ptr.spin(false); ptr.setPull(0f); ptr.setVisibility(View.VISIBLE); }
                }
                if (!pulling && fwdOk && Math.abs(mx) > 8 * d0 && Math.abs(mx) > Math.abs(my) * 1.2f) { fwd = true; toWeb(down); }
                if (fwd || pulling) { MotionEvent c0 = MotionEvent.obtain(e); c0.setAction(MotionEvent.ACTION_CANCEL); super.onTouchEvent(c0); c0.recycle(); }
            }
            if (fwd) { toWeb(e); if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) fwd = false; return true; }
            if (pulling) {
                float d = getResources().getDisplayMetrics().density;
                if (a == MotionEvent.ACTION_MOVE) {
                    float dy = (e.getY() - y0) / d;
                    boolean was = ptr.rdy;
                    ptr.setPull(Math.max(0f, Math.min(100f, (dy - 40f) * 0.4f)));
                    if (ptr.rdy && !was) performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP);
                } else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
                    pulling = false;
                    if (a == MotionEvent.ACTION_UP && ptr.rdy) {
                        busyPtr = true;
                        ptr.spin(true); ptr.setPull(64f); if (rv != null) rv.animate().alpha(0.55f).setDuration(150).start();
                        js("(window._ppHomeGo?window._ppHomeGo():location.reload())");
                        hd.postDelayed(new Runnable() { @Override public void run() { busyPtr = false; hidePtr(); } }, 6000);
                    } else hidePtr();
                }
                return true;
            }
            return super.onTouchEvent(e);
        }
    }

    private void loadHero(final ImageView iv, String url, final int bw0, final int bh0, final boolean fade) {
        final int bw = Math.max(1, bw0), bh = Math.max(1, bh0);
        Glide.with(act).asBitmap().load(url).into(new CustomTarget<Bitmap>(bw, bh) {
            @Override public void onResourceReady(Bitmap bmp, Transition<? super Bitmap> t) {
                iv.setImageBitmap(bmp);
                float s = Math.max((float) bw / bmp.getWidth(), (float) bh / bmp.getHeight());
                Matrix m = new Matrix();
                m.setScale(s, s);
                m.postTranslate((bw - bmp.getWidth() * s) / 2f, 0f);
                iv.setImageMatrix(m);
                if (fade) { iv.setAlpha(0f); iv.animate().alpha(1f).setDuration(320).start(); }
            }
            @Override public void onLoadCleared(Drawable d) { }
        });
    }

    private View makeBox(JSONObject b) {
        View v;
        try {
            if (b.has("hb")) {
                ImageView iv = new ImageView(act);
                iv.setScaleType(ImageView.ScaleType.MATRIX);
                loadHero(iv, b.getString("hb"), px(b.optDouble("w")), px(b.optDouble("h")), false);
                v = iv;
            } else if (b.has("im")) {
                ImageView iv = new ImageView(act);
                boolean crop = b.optInt("oc", 1) == 1;
                iv.setScaleType(crop ? ImageView.ScaleType.CENTER_CROP : ImageView.ScaleType.FIT_CENTER);
                final float rad = dp(b.optDouble("br", 0));
                if (rad > 0f) {
                    iv.setClipToOutline(true);
                    iv.setOutlineProvider(new ViewOutlineProvider() { @Override public void getOutline(View vw, Outline ol) { ol.setRoundRect(0, 0, vw.getWidth(), vw.getHeight(), rad); } });
                }
                double fl = b.optDouble("f", 1);
                if (fl < 1) { int gg = (int) Math.round(fl * 255); iv.setColorFilter(new LightingColorFilter(0xFF000000 | (gg << 16) | (gg << 8) | gg, 0)); }
                RequestBuilder<Drawable> rb = Glide.with(act).load(b.getString("im")).override(Math.max(1, px(b.optDouble("w"))), Math.max(1, px(b.optDouble("h"))));
                if (crop) rb = rb.centerCrop();
                rb.transition(com.bumptech.glide.load.resource.drawable.DrawableTransitionOptions.withCrossFade(180)).into(iv);
                v = iv;
            } else if (b.has("ov")) {
                v = new Ov(act);
            } else if (b.has("sv") || b.has("gl")) {
                v = iconBox(b);
            } else if (b.has("t")) {
                v = textBox(b);
            } else {
                v = new View(act);
                GradientDrawable d = new GradientDrawable();
                if (b.has("g")) {
                    JSONArray g = b.getJSONArray("g");
                    d.setOrientation(ori(g.getInt(0)));
                    d.setColors(new int[]{g.getInt(1), g.getInt(2)});
                } else {
                    d.setColor(b.optInt("bg", 0));
                }
                d.setCornerRadius(dp(b.optDouble("br", 0)));
                if (b.has("bw")) d.setStroke(Math.max(1, px(b.getDouble("bw"))), b.getInt("bc"));
                v.setBackground(d);
            }
            if (b.has("a")) {
                final String a = b.optString("a"), ar = b.optString("ar");
                v.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View x) { if ("info".equals(a)) skelShow(); js("window._ppHm&&_ppHm.act(" + JSONObject.quote(a) + "," + JSONObject.quote(ar) + ")"); }
                });
            }
            return v;
        } catch (Throwable t) { return new View(act); }
    }

    private View iconBox(JSONObject b) throws Exception {
        if (b.has("sv")) {
            PV pv2 = new PV(act);
            JSONArray ps = b.getJSONArray("sv");
            for (int i = 0; i < ps.length(); i++) { try { pv2.ps.add(PathParser.createPathFromPathData(ps.getString(i))); } catch (Throwable t) { } }
            pv2.vb = (float) b.optDouble("vb", 24); pv2.fill = b.optInt("f"); pv2.stroke = b.optInt("s"); pv2.sw = (float) b.optDouble("sw", 0);
            return pv2;
        }
        String name = b.optString("gl");
        String d = glyph(name);
        if (d != null) {
            PV pv2 = new PV(act);
            pv2.ps.add(PathParser.createPathFromPathData(d));
            pv2.fill = b.optInt("c");
            return pv2;
        }
        if (msym != null && name.length() > 0) {
            TextView t = new TextView(act);
            t.setIncludeFontPadding(false);
            t.setTypeface(msym);
            t.setText(name);
            t.setTextSize(TypedValue.COMPLEX_UNIT_DIP, (float) b.optDouble("fs", 24));
            t.setTextColor(b.optInt("c", 0xFFFFFFFF));
            t.setGravity(Gravity.CENTER);
            t.setSingleLine(true);
            t.setFontFeatureSettings("'liga' 1");
            return t;
        }
        return new View(act);
    }

    private View textBox(JSONObject b) throws Exception {
        TextView t = new TextView(act);
        double fs = b.optDouble("fs", 14);
        t.setIncludeFontPadding(false);
        t.setText(b.getString("t"));
        t.setTextSize(TypedValue.COMPLEX_UNIT_DIP, (float) fs);
        t.setTypeface(tf(b.optInt("fw", 400), b.optInt("ff")));
        t.setTextColor(b.optInt("c", 0xFFFFFFFF));
        double ls = b.optDouble("ls", 0);
        if (ls != 0) t.setLetterSpacing((float) (ls / fs));
        int ml = b.optInt("ml", 1);
        t.setGravity(Gravity.TOP | Gravity.START);
        if (ml > 1) {
            t.setMaxLines(ml);
            Paint.FontMetrics fm = t.getPaint().getFontMetrics();
            t.setLineSpacing(dp(b.optDouble("lh", fs * 1.2)) - (fm.descent - fm.ascent), 1f);
            t.setEllipsize(TextUtils.TruncateAt.END);
        } else if (b.optInt("el") == 1) {
            t.setSingleLine(true);
            t.setEllipsize(TextUtils.TruncateAt.END);
        } else {
            t.setMaxLines(1);
            t.setHorizontallyScrolling(true);
        }
        if (b.optInt("ul") == 1) t.setPaintFlags(t.getPaintFlags() | Paint.UNDERLINE_TEXT_FLAG);
        JSONArray sh = b.optJSONArray("sh");
        if (sh != null) t.setShadowLayer(dp(sh.getDouble(3)), dp(sh.getDouble(1)), dp(sh.getDouble(2)), sh.getInt(0));
        return t;
    }

    private FrameLayout.LayoutParams lpFor(JSONObject b) {
        int w = px(b.optDouble("w")), h = px(b.optDouble("h"));
        if (b.has("t") && b.optInt("ml", 1) <= 1 && b.optInt("el") != 1) w += px(3);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(w, h);
        lp.leftMargin = px(b.optDouble("x")); lp.topMargin = px(b.optDouble("y"));
        return lp;
    }

    private void clearImgs(ViewGroup f) {
        for (int i = 0; i < f.getChildCount(); i++) {
            View c = f.getChildAt(i);
            if (c instanceof ImageView) { try { Glide.with(act).clear(c); } catch (Throwable t) { } }
        }
    }

    private void addBoxes(FrameLayout f, JSONArray bx) {
        for (int i = 0; i < bx.length(); i++) {
            JSONObject b = bx.optJSONObject(i);
            if (b == null) { f.addView(new View(act), new FrameLayout.LayoutParams(0, 0)); continue; }
            f.addView(makeBox(b), lpFor(b));
        }
    }

    private class Adapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
        @Override public int getItemViewType(int p) { return items.get(p).k.equals("r") ? 1 : 0; }
        @Override public int getItemCount() { return items.size(); }
        @Override public RecyclerView.ViewHolder onCreateViewHolder(ViewGroup parent, int t) { return t == 1 ? new RowVH() : new PlainVH(); }
        @Override public void onBindViewHolder(RecyclerView.ViewHolder h, int p) {
            Item it = items.get(p);
            int hh0 = px(it.h), tm0 = px(it.gap);
            ViewGroup.LayoutParams ol = h.itemView.getLayoutParams();
            if (!(ol instanceof RecyclerView.LayoutParams) || ol.width != -1 || ol.height != hh0 || ((RecyclerView.LayoutParams) ol).topMargin != tm0) {
                RecyclerView.LayoutParams lp = new RecyclerView.LayoutParams(-1, hh0);
                lp.topMargin = tm0;
                h.itemView.setLayoutParams(lp);
            }
            if (h instanceof RowVH) ((RowVH) h).bind(it); else ((PlainVH) h).bind(it);
        }
        @Override public void onViewRecycled(RecyclerView.ViewHolder h) { if (h instanceof RowVH) ((RowVH) h).save(); }
    }

    private class PlainVH extends RecyclerView.ViewHolder {
        final FrameLayout f;
        String id = "", hsSig = "";
        final ArrayList<String> sig = new ArrayList<String>();
        HorizontalScrollView hsv;
        PlainVH() { super(new FrameLayout(act)); f = (FrameLayout) itemView; }
        void bind(Item it) {
            String hs = it.hs == null ? "" : it.hs.toString();
            boolean same = id.equals(it.id) && sig.size() == it.bx.length() && hsSig.equals(hs) && f.getChildCount() == it.bx.length() + (it.hs == null ? 0 : 1);
            if (same) {
                try {
                    for (int i = 0; i < it.bx.length(); i++) {
                        JSONObject b = it.bx.getJSONObject(i);
                        String s = b.toString();
                        if (s.equals(sig.get(i))) continue;
                        JSONObject ob = new JSONObject(sig.get(i));
                        View cur = f.getChildAt(i);
                        if (b.has("hb") && ob.has("hb") && cur instanceof ImageView) {
                            FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) cur.getLayoutParams();
                            lp.width = px(b.optDouble("w")); lp.height = px(b.optDouble("h"));
                            cur.setLayoutParams(lp);
                            if (!ob.optString("hb").equals(b.optString("hb"))) loadHero((ImageView) cur, b.optString("hb"), lp.width, lp.height, true);
                        } else {
                            f.removeViewAt(i);
                            f.addView(makeBox(b), i, lpFor(b));
                        }
                        sig.set(i, s);
                    }
                } catch (Throwable t) { same = false; }
            }
            if (!same) rebuild(it, hs);
        }
        void rebuild(Item it, String hs) {
            clearImgs(f); f.removeAllViews(); sig.clear(); hsv = null;
            addBoxes(f, it.bx);
            for (int i = 0; i < it.bx.length(); i++) { JSONObject b = it.bx.optJSONObject(i); sig.add(b == null ? "" : b.toString()); }
            if (it.hs != null) {
                JSONObject h = it.hs;
                HorizontalScrollView sv = new HorizontalScrollView(act);
                sv.setHorizontalScrollBarEnabled(false);
                sv.setOverScrollMode(View.OVER_SCROLL_NEVER);
                FrameLayout in = new FrameLayout(act);
                JSONArray hb = h.optJSONArray("bx");
                if (hb != null) addBoxes(in, hb);
                sv.addView(in, new FrameLayout.LayoutParams(px(h.optDouble("cw")), -1));
                FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(px(h.optDouble("w")), px(h.optDouble("h")));
                lp.leftMargin = px(h.optDouble("x")); lp.topMargin = px(h.optDouble("y"));
                f.addView(sv, lp);
                hsv = sv;
            }
            id = it.id; hsSig = hs;
        }
    }

    private class RowVH extends RecyclerView.ViewHolder {
        final RecyclerView inner; final LinearLayoutManager lm; Item cur;
        RowVH() {
            super(new FrameLayout(act));
            inner = new RecyclerView(act);
            lm = new LinearLayoutManager(act, LinearLayoutManager.HORIZONTAL, false);
            lm.setInitialPrefetchItemCount(4);
            inner.setLayoutManager(lm);
            inner.setRecycledViewPool(pool);
            inner.setHasFixedSize(true);
            inner.setItemAnimator(null);
            inner.setOverScrollMode(View.OVER_SCROLL_NEVER);
            inner.setClipToPadding(false);
            inner.addOnScrollListener(new RecyclerView.OnScrollListener() {
                long last = 0;
                @Override public void onScrolled(RecyclerView r, int dx, int dy) {
                    lastScrollAt = SystemClock.uptimeMillis();
                    Item it = cur;
                    if (it == null || !it.more || dx <= 0) return;
                    if (lm.findLastVisibleItemPosition() >= it.cards.size() - 4) {
                        long n = System.currentTimeMillis();
                        if (n - last > 1200) { last = n; js("window._ppHm&&_ppHm.more(" + JSONObject.quote(it.id) + ")"); }
                    }
                }
            });
        }
        void save() { if (cur != null) cur.state = lm.onSaveInstanceState(); }
        void bind(Item it) {
            save();
            cur = it;
            FrameLayout f = (FrameLayout) itemView;
            clearImgs(f);
            f.removeAllViews();
            addBoxes(f, it.bx);
            JSONObject rp = it.rp;
            if (rp == null) return;
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-1, px(rp.optDouble("h")));
            lp.topMargin = px(rp.optDouble("top"));
            inner.setPadding(px(rp.optDouble("pl")), px(rp.optDouble("pt")), 0, 0);
            CardAdapter ca = new CardAdapter(it);
            it.ca = ca;
            inner.setAdapter(ca);
            f.addView(inner, lp);
            if (it.state != null) lm.onRestoreInstanceState(it.state);
        }
    }

    private class CardAdapter extends RecyclerView.Adapter<CardVH> {
        final Item it;
        CardAdapter(Item i) { it = i; }
        @Override public int getItemCount() { return it.cards.size(); }
        @Override public CardVH onCreateViewHolder(ViewGroup p, int t) { return new CardVH(); }
        @Override public void onBindViewHolder(CardVH h, int i) { h.bind(it, it.cards.get(i)); }
    }

    private class PosterRetry implements com.bumptech.glide.request.RequestListener<Drawable> {
        final ImageView v; final String url; final int n;
        PosterRetry(ImageView v, String url, int n) { this.v = v; this.url = url; this.n = n; v.setTag(url); }
        @Override public boolean onLoadFailed(com.bumptech.glide.load.engine.GlideException e, Object model, com.bumptech.glide.request.target.Target<Drawable> t, boolean first) {
            if (n >= 8) return false;
            final int next = n + 1;
            v.postDelayed(new Runnable() { @Override public void run() {
                try {
                    if (!url.equals(v.getTag()) || v.getDrawable() != null) return;
                    if (v.getWidth() <= 0 || v.getHeight() <= 0) { new PosterRetry(v, url, next).onLoadFailed(null, null, null, false); return; }
                    Glide.with(act).load(url).listener(new PosterRetry(v, url, next)).override(v.getWidth(), v.getHeight()).centerCrop().into(v);
                } catch (Throwable x) { }
            } }, 1500L * next);
            return false;
        }
        @Override public boolean onResourceReady(Drawable r, Object model, com.bumptech.glide.request.target.Target<Drawable> t, com.bumptech.glide.load.DataSource ds, boolean first) { return false; }
    }

    private com.bumptech.glide.RequestManager glmCache;
    private com.bumptech.glide.RequestManager glm() { if (glmCache == null) glmCache = Glide.with(act); return glmCache; }

    private class CardVH extends RecyclerView.ViewHolder {
        final ImageView img; float rad = 6f; Item cur; String pid = "";
        CardVH() {
            super(new FrameLayout(act));
            final FrameLayout f = (FrameLayout) itemView;
            img = new ImageView(act);
            img.setScaleType(ImageView.ScaleType.CENTER_CROP);
            f.addView(img, new FrameLayout.LayoutParams(-1, -1));
            f.setClipToOutline(true);
            f.setOutlineProvider(new ViewOutlineProvider() {
                @Override public void getOutline(View v, Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), dp(rad)); }
            });
            f.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    int p = getAdapterPosition();
                    if (p >= 0 && cur != null) { skelShow(); js("window._ppHm&&_ppHm.tap(" + JSONObject.quote(cur.id) + "," + p + ")"); }
                }
            });
        }
        void bind(Item it, JSONObject c) {
            if (pvHolder == this) pvStop();
            cur = it; pid = c.optString("d");
            FrameLayout f = (FrameLayout) itemView;
            JSONObject rp = it.rp;
            int cw0 = px(rp.optDouble("cw")), ch0 = px(rp.optDouble("ch")), gp0 = px(rp.optDouble("g"));
            ViewGroup.LayoutParams ol = f.getLayoutParams();
            if (!(ol instanceof RecyclerView.LayoutParams) || ol.width != cw0 || ol.height != ch0 || ((RecyclerView.LayoutParams) ol).rightMargin != gp0) {
                RecyclerView.LayoutParams lp = new RecyclerView.LayoutParams(cw0, ch0);
                lp.rightMargin = gp0;
                f.setLayoutParams(lp);
            }
            rad = (float) c.optDouble("br", 6);
            f.setBackgroundColor(0xFF1A1A1A);
            f.invalidateOutline();
            while (f.getChildCount() > 1) f.removeViewAt(1);
            String u = c.optString("i");
            if (u.length() > 0) glm().load(u).listener(new PosterRetry(img, u, 0)).override(px(rp.optDouble("cw")), px(rp.optDouble("ch"))).centerCrop().transition(com.bumptech.glide.load.resource.drawable.DrawableTransitionOptions.withCrossFade(180)).into(img);
            else img.setImageDrawable(null);
            double fl = c.optDouble("f", 1);
            if (fl < 1) { int g = (int) Math.round(fl * 255); img.setColorFilter(new LightingColorFilter(0xFF000000 | (g << 16) | (g << 8) | g, 0)); }
            else img.clearColorFilter();
            JSONArray bx = c.optJSONArray("bx");
            if (bx != null) addBoxes(f, bx);
        }
    }

    private void pvIconSet() {
        if (pvIcon == null) return;
        pvIcon.ps.clear();
        pvIcon.ps.add(PathParser.createPathFromPathData(pvMuted ? VOL_OFF : VOL_ON));
        pvIcon.invalidate();
    }

    private void pvBuild() {
        androidx.media3.exoplayer.DefaultLoadControl lc = new androidx.media3.exoplayer.DefaultLoadControl.Builder().setBufferDurationsMs(2000, 8000, 300, 800).build();
        pv = new androidx.media3.exoplayer.ExoPlayer.Builder(act)
            .setMediaSourceFactory(new androidx.media3.exoplayer.source.DefaultMediaSourceFactory(NetFactory.getCached(act.getApplicationContext())))
            .setLoadControl(lc).build();
        pv.addListener(new androidx.media3.common.Player.Listener() {
            @Override public void onRenderedFirstFrame() {
                try {
                    androidx.media3.common.VideoSize vs = pv.getVideoSize();
                    TextureView t = pvTex;
                    if (t != null) {
                        int vw = vs.width, vh = vs.height, W = t.getWidth(), H = t.getHeight();
                        if (vw > 0 && vh > 0 && W > 0 && H > 0) {
                            float sc = Math.max((float) W / vw, (float) H / vh);
                            Matrix m = new Matrix();
                            m.setScale(vw * sc / W, vh * sc / H, W / 2f, H / 2f);
                            t.setTransform(m);
                        }
                        t.animate().alpha(1f).setDuration(400).start();
                    }
                    if (pvBtn != null) pvBtn.setVisibility(View.VISIBLE);
                } catch (Throwable e) { }
            }
            @Override public void onPlaybackStateChanged(int st) {
                if (st == androidx.media3.common.Player.STATE_ENDED) { pvEnded = true; pvStop(); }
            }
            @Override public void onPlayerError(androidx.media3.common.PlaybackException e) { pvStop(); }
        });
    }

    private void pvBegin(String id, String url, boolean muted) {
        pvStop();
        int pi = rowIndex("row-promoted");
        if (pi < 0 || rv == null) return;
        RecyclerView.ViewHolder vh = rv.findViewHolderForAdapterPosition(pi);
        if (!(vh instanceof RowVH)) return;
        RecyclerView in = ((RowVH) vh).inner;
        CardVH target = null;
        for (int c = 0; c < in.getChildCount(); c++) {
            RecyclerView.ViewHolder ch = in.getChildViewHolder(in.getChildAt(c));
            if (ch instanceof CardVH && id.equals(((CardVH) ch).pid)) { target = (CardVH) ch; break; }
        }
        if (target == null) return;
        if (pv == null) pvBuild();
        pvHolder = target; pvPid = id; pvMuted = muted; pvStartAt = SystemClock.uptimeMillis();
        FrameLayout f = (FrameLayout) target.itemView;
        pvTex = new TextureView(act);
        pvTex.setAlpha(0f);
        f.addView(pvTex, new FrameLayout.LayoutParams(-1, -1));
        FrameLayout btn = new FrameLayout(act);
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL); g.setColor(0x99000000);
        btn.setBackground(g);
        pvIcon = new PV(act); pvIcon.vb = 24f; pvIcon.fill = 0xFFFFFFFF;
        btn.addView(pvIcon, new FrameLayout.LayoutParams(px(17.6), px(17.6), Gravity.CENTER));
        FrameLayout.LayoutParams bl = new FrameLayout.LayoutParams(px(28.8), px(28.8));
        bl.gravity = Gravity.BOTTOM | Gravity.END; bl.rightMargin = px(6.4); bl.bottomMargin = px(6.4);
        btn.setVisibility(View.INVISIBLE);
        btn.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View x) { js("window._ppHm&&_ppHm.mute()"); } });
        f.addView(btn, bl);
        pvBtn = btn;
        pvIconSet();
        pv.setVolume(muted ? 0f : 1f);
        pv.setVideoTextureView(pvTex);
        int hs = url.indexOf('#');
        pv.setMediaItem(androidx.media3.common.MediaItem.fromUri(hs >= 0 ? url.substring(0, hs) : url));
        pv.prepare();
        pv.setPlayWhenReady(true);
    }

    private boolean pvEnded = false; private long pvAdvAt = 0;

    private void pvStop() {
        pvPending = "";
        if (pv != null) { try { pv.stop(); pv.clearMediaItems(); if (pvTex != null) pv.clearVideoTextureView(pvTex); } catch (Throwable t) { } }
        if (pvHolder != null) {
            try {
                FrameLayout f = (FrameLayout) pvHolder.itemView;
                if (pvTex != null) f.removeView(pvTex);
                if (pvBtn != null) f.removeView(pvBtn);
            } catch (Throwable t) { }
        }
        pvHolder = null; pvTex = null; pvBtn = null; pvIcon = null; pvPid = "";
    }

    private void pvCheck() {
        try {
            if (rv == null || rv.getVisibility() != View.VISIBLE) { if (pvHolder != null) pvStop(); return; }
            long now = SystemClock.uptimeMillis();
            int pi = rowIndex("row-promoted");
            RecyclerView.ViewHolder vh = pi >= 0 ? rv.findViewHolderForAdapterPosition(pi) : null;
            if (!(vh instanceof RowVH)) { if (pvHolder != null) pvStop(); played.clear(); candId = ""; return; }
            RecyclerView in = ((RowVH) vh).inner;
            Rect r = new Rect();
            String best = ""; boolean any = false; float playRatio = -1f;
            for (int c = 0; c < in.getChildCount(); c++) {
                View v = in.getChildAt(c);
                int w = v.getWidth(), h = v.getHeight();
                if (w <= 0 || h <= 0 || !v.getGlobalVisibleRect(r)) continue;
                float ratio = (r.width() * (float) r.height()) / ((float) w * h);
                RecyclerView.ViewHolder ch = in.getChildViewHolder(v);
                if (!(ch instanceof CardVH)) continue;
                String pid = ((CardVH) ch).pid;
                if (pid.length() == 0) continue;
                if (ratio >= 0.6f) any = true;
                if (pid.equals(pvPid)) playRatio = ratio;
                if (best.length() == 0 && ratio >= 0.6f && !played.contains(pid)) best = pid;
            }
            if (!any) played.clear();
            if (pvHolder != null) { if (playRatio < 0.5f || now - pvStartAt > 35000) pvStop(); return; }
            if (pvPending.length() > 0) { if (now - pvReqAt > 6000) pvPending = ""; return; }
            if (now - lastScrollAt < 250 || rv.getScrollState() != RecyclerView.SCROLL_STATE_IDLE || in.getScrollState() != RecyclerView.SCROLL_STATE_IDLE) { candId = ""; return; }
            if (best.length() > 0) pvEnded = false;
            if (best.length() == 0) {
                candId = "";
                if (pvEnded && now - pvAdvAt > 1200) {
                    pvEnded = false; pvAdvAt = now;
                    try {
                        LinearLayoutManager ilm = (LinearLayoutManager) in.getLayoutManager();
                        int n = in.getAdapter() != null ? in.getAdapter().getItemCount() : 0;
                        int tgt = ilm.findLastVisibleItemPosition() + 1;
                        if (tgt >= n) { played.clear(); tgt = 0; }
                        androidx.recyclerview.widget.LinearSmoothScroller sc = new androidx.recyclerview.widget.LinearSmoothScroller(act) {
                            @Override protected int getHorizontalSnapPreference() { return SNAP_TO_START; }
                        };
                        sc.setTargetPosition(tgt);
                        ilm.startSmoothScroll(sc);
                    } catch (Throwable t) { }
                }
                return;
            }
            if (!best.equals(candId)) { candId = best; candSince = now; return; }
            if (now - candSince < 200) return;
            pvPending = best; pvReqAt = now; played.add(best); candId = "";
            js("window._ppHm&&_ppHm.prev(" + JSONObject.quote(best) + ")");
        } catch (Throwable t) { }
    }
}
