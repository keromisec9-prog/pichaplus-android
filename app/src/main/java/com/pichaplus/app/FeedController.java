package com.pichaplus.app;

import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LightingColorFilter;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Parcelable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.webkit.JavascriptInterface;
import android.webkit.WebView;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.core.graphics.PathParser;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.bumptech.glide.Glide;
import com.bumptech.glide.RequestBuilder;
import java.util.ArrayList;
import org.json.JSONArray;
import org.json.JSONObject;

public class FeedController {
    private final Activity act;
    private final WebView web;
    private RecyclerView rv;
    private LinearLayoutManager flm;
    private Adapter ad;
    private final ArrayList<Item> items = new ArrayList<Item>();
    private final RecyclerView.RecycledViewPool pool = new RecyclerView.RecycledViewPool();
    private final Typeface[] inter = new Typeface[4];
    private Typeface bebas, msym;
    private boolean fontsDone = false;
    private long lastMore = 0;
    private boolean navHid = false;
    private final java.util.HashSet<String> fvWarm = new java.util.HashSet<String>();
    private void fpGone() {
        if (rv == null) return;
        for (int c = 0; c < rv.getChildCount(); c++) {
            View v = rv.getChildAt(c);
            if (v.getBottom() > 0) continue;
            RecyclerView.ViewHolder vh = rv.getChildViewHolder(v);
            if (!(vh instanceof RowVH)) continue;
            Item it = ((RowVH) vh).cur;
            if (it == null || !it.k.equals("r") || !it.id.startsWith("fp")) continue;
            int p = items.indexOf(it);
            if (p < 0) continue;
            items.remove(p);
            ad.notifyItemRemoved(p);
            js("window._ppFn&&_ppFn.fpgone(" + JSONObject.quote(it.id) + ")");
            return;
        }
    }

    private class FeedRv extends RecyclerView {
        float x0, y0; boolean fwd, fwdOk, navBlock; android.view.MotionEvent down;
        FeedRv(Context c) { super(c); }
        private boolean inRow(float x, float y) {
            View ch = findChildViewUnder(x, y);
            if (ch == null) return false;
            RecyclerView.ViewHolder vh = getChildViewHolder(ch);
            float ly = y - ch.getTop();
            if (vh instanceof ChipsVH) return true;
            if (vh instanceof RowVH) { View in = ((RowVH) vh).inner; return in.getParent() != null && ly >= in.getTop() && ly <= in.getBottom(); }
            return false;
        }
        private void toWeb(android.view.MotionEvent e) {
            android.view.MotionEvent m = android.view.MotionEvent.obtain(e);
            m.offsetLocation(getLeft() - web.getLeft(), getTop() - web.getTop());
            try { web.dispatchTouchEvent(m); } catch (Throwable t) { }
            m.recycle();
        }
        @Override public boolean dispatchTouchEvent(android.view.MotionEvent e) {
            int am = e.getActionMasked();
            if (am == android.view.MotionEvent.ACTION_DOWN) navBlock = navPx > 0 && e.getY() > getHeight() - navPx * navShow;
            if (navBlock) { if (am == android.view.MotionEvent.ACTION_UP || am == android.view.MotionEvent.ACTION_CANCEL) navBlock = false; return false; }
            return super.dispatchTouchEvent(e);
        }
        @Override public boolean onInterceptTouchEvent(android.view.MotionEvent e) {
            int a = e.getActionMasked();
            float d = getResources().getDisplayMetrics().density;
            if (a == android.view.MotionEvent.ACTION_DOWN) {
                if (down != null) { down.recycle(); down = null; }
                down = android.view.MotionEvent.obtain(e);
                x0 = e.getX(); y0 = e.getY(); fwd = false;
                fwdOk = !inRow(x0, y0) && x0 > 24 * d && x0 < getWidth() - 24 * d;
            } else if (a == android.view.MotionEvent.ACTION_MOVE) {
                if (fwd) return true;
                float dx = e.getX() - x0, dy = e.getY() - y0;
                if (fwdOk && Math.abs(dx) > 8 * d && Math.abs(dx) > Math.abs(dy) * 1.2f) {
                    fwd = true;
                    if (down != null) toWeb(down);
                    toWeb(e);
                    return true;
                }
            }
            return super.onInterceptTouchEvent(e);
        }
        @Override public boolean onTouchEvent(android.view.MotionEvent e) {
            int a = e.getActionMasked();
            if (fwd) {
                toWeb(e);
                if (a == android.view.MotionEvent.ACTION_UP || a == android.view.MotionEvent.ACTION_CANCEL) { fwd = false; if (down != null) { down.recycle(); down = null; } }
                return true;
            }
            return super.onTouchEvent(e);
        }
    }


    private FrameLayout shRoot; private android.widget.LinearLayout shSheet;
    private TextView shTitle, shLbl1, shLbl2, shN1, shN2;
    private FvIc shIcList, shIcPlay, shIcLike;
    private boolean sheetOn = false;
    private static final String BM_PATH = "M6 3h12v18l-6-4-6 4V3z";
    private static final String BM_PLUS = "M12 7v6M9 10h6";
    private static final String BM_CHECK = "M9 9.5l2 2 4-4";
    private static final String SH_PLAY = "M320-273v-414q0-17 12-28.5t28-11.5q5 0 10.5 1.5T381-721l326 207q9 6 13.5 15t4.5 19q0 10-4.5 19T707-446L381-239q-5 3-10.5 4.5T360-233q-16 0-28-11.5T320-273Zm80-207Zm0 134 210-134-210-134v268Z";
    private static final String SH_HEART = "M480-147q-14 0-28.5-5T426-168l-69-63q-106-97-191.5-192.5T80-634q0-94 63-157t157-63q53 0 100 22.5t80 61.5q33-39 80-61.5T660-854q94 0 157 63t63 157q0 115-85 211T602-230l-68 62q-11 11-25.5 16t-28.5 5Zm-38-543q-29-41-62-62.5T300-774q-60 0-100 40t-40 100q0 52 37 110.5T285.5-410q51.5 55 106 103t88.5 79q34-31 88.5-79t106-103Q726-465 763-523.5T800-634q0-60-40-100t-100-40q-47 0-80 21.5T518-690q-7 10-17 15t-21 5q-11 0-21-5t-17-15Zm38 189Z";
    private static final String SH_HEART_ON = "M480-147q-14 0-28.5-5T426-168l-69-63q-106-97-191.5-192.5T80-634q0-94 63-157t157-63q53 0 100 22.5t80 61.5q33-39 80-61.5T660-854q94 0 157 63t63 157q0 115-85 211T602-230l-68 62q-11 11-25.5 16t-28.5 5Z";
    private static FeedController fvInst;
    static boolean handleBack() {
        final FeedController f = fvInst;
        if (f == null || !f.sheetOn) return false;
        f.shHide(); f.js("window._ppFeedSheet&&_ppFeedSheet.close()");
        return true;
    }
    private class FvIc extends View {
        final ArrayList<Path> ps = new ArrayList<Path>(); final ArrayList<int[]> st = new ArrayList<int[]>();
        final Paint pa = new Paint(Paint.ANTI_ALIAS_FLAG); float vb = 24f, oy = 0f;
        FvIc(Context c) { super(c); }
        void clear() { ps.clear(); st.clear(); }
        void add(String d, int fill, int stroke) { try { ps.add(PathParser.createPathFromPathData(d)); st.add(new int[]{fill, stroke}); } catch (Throwable t) { } invalidate(); }
        @Override protected void onDraw(Canvas c) {
            float s = getWidth() / vb; c.translate(0f, oy * s);
            c.scale(s, s);
            for (int i = 0; i < ps.size(); i++) {
                int[] q = st.get(i);
                if (q[0] != 0) { pa.setStyle(Paint.Style.FILL); pa.setColor(q[0]); c.drawPath(ps.get(i), pa); }
                if (q[1] != 0) { pa.setStyle(Paint.Style.STROKE); pa.setStrokeWidth(2f); pa.setStrokeJoin(Paint.Join.ROUND); pa.setStrokeCap(Paint.Cap.ROUND); pa.setColor(q[1]); c.drawPath(ps.get(i), pa); }
            }
        }
    }
    private TextView shGlyph(String name) {
        TextView t = new TextView(act);
        t.setIncludeFontPadding(false);
        if (msym != null) t.setTypeface(msym);
        t.setText(name);
        t.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 24f);
        t.setTextColor(0xFFFFFFFF);
        t.setGravity(Gravity.CENTER);
        t.setSingleLine(true);
        t.setFontFeatureSettings("'liga' 1");
        return t;
    }
    private android.widget.LinearLayout shRow(View icon, TextView lbl, TextView pill, final String a) {
        android.widget.LinearLayout r = new android.widget.LinearLayout(act);
        r.setOrientation(android.widget.LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(px(20), px(14), px(20), px(14));
        r.addView(icon, new android.widget.LinearLayout.LayoutParams(px(24), px(24)));
        lbl.setIncludeFontPadding(false);
        lbl.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 16f);
        lbl.setTextColor(0xFFFFFFFF);
        lbl.setTypeface(tf(400, 0));
        lbl.setSingleLine(true);
        android.widget.LinearLayout.LayoutParams ll = new android.widget.LinearLayout.LayoutParams(0, -2, 1f);
        ll.leftMargin = px(16);
        r.addView(lbl, ll);
        if (pill != null) {
            pill.setIncludeFontPadding(false);
            pill.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12.5f);
            pill.setTypeface(tf(600, 0));
            pill.setPadding(px(10), px(3), px(10), px(3));
            pill.setVisibility(View.GONE);
            r.addView(pill, new android.widget.LinearLayout.LayoutParams(-2, -2));
        }
        r.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View x) {
            if ("play".equals(a)) shHide();
            js("window._ppFeedSheet&&_ppFeedSheet.act(" + JSONObject.quote(a) + ")");
        } });
        return r;
    }
    private void shBuild() {
        if (shRoot != null) return;
        ViewGroup root = (ViewGroup) act.findViewById(android.R.id.content);
        if (root == null) return;
        FrameLayout rt = new FrameLayout(act);
        rt.setVisibility(View.GONE);
        View scrim = new View(act);
        scrim.setBackgroundColor(0x8C000000);
        scrim.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View x) { shHide(); js("window._ppFeedSheet&&_ppFeedSheet.close()"); } });
        rt.addView(scrim, new FrameLayout.LayoutParams(-1, -1));
        android.widget.LinearLayout sh = new android.widget.LinearLayout(act);
        sh.setOrientation(android.widget.LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF212121);
        float rr = dp(16);
        bg.setCornerRadii(new float[]{rr, rr, rr, rr, 0f, 0f, 0f, 0f});
        sh.setBackground(bg);
        sh.setPadding(0, px(8), 0, px(12));
        sh.setClickable(true);
        shTitle = new TextView(act);
        shTitle.setIncludeFontPadding(false);
        shTitle.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14.4f);
        shTitle.setTypeface(tf(600, 0));
        shTitle.setTextColor(0xB3FFFFFF);
        shTitle.setSingleLine(true);
        shTitle.setEllipsize(TextUtils.TruncateAt.END);
        shTitle.setPadding(px(20), px(12), px(20), px(12));
        sh.addView(shTitle, new android.widget.LinearLayout.LayoutParams(-1, -2));
        shIcPlay = new FvIc(act); shIcPlay.vb = 960f; shIcPlay.oy = 960f; shIcPlay.add(SH_PLAY, 0xFFFFFFFF, 0);
        TextView pl = new TextView(act); pl.setText("Play");
        sh.addView(shRow(shIcPlay, pl, null, "play"), new android.widget.LinearLayout.LayoutParams(-1, -2));
        shIcList = new FvIc(act); shLbl1 = new TextView(act); shN1 = new TextView(act);
        sh.addView(shRow(shIcList, shLbl1, shN1, "list"), new android.widget.LinearLayout.LayoutParams(-1, -2));
        shIcLike = new FvIc(act); shIcLike.vb = 960f; shIcLike.oy = 960f; shIcLike.add(SH_HEART, 0xFFFFFFFF, 0); shLbl2 = new TextView(act); shN2 = new TextView(act);
        sh.addView(shRow(shIcLike, shLbl2, shN2, "like"), new android.widget.LinearLayout.LayoutParams(-1, -2));
        rt.addView(sh, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
        root.addView(rt, new FrameLayout.LayoutParams(-1, -1));
        shRoot = rt; shSheet = sh;
    }
    private void shPill(TextView p, String txt, boolean on, int col) {
        if (txt == null || txt.length() == 0) { p.setVisibility(View.GONE); return; }
        p.setText(txt); p.setVisibility(View.VISIBLE);
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(5));
        g.setColor(on ? ((col & 0x00FFFFFF) | 0x24000000) : 0x14FFFFFF);
        p.setBackground(g);
        p.setTextColor(on ? col : 0xB8FFFFFF);
    }
    private void shState(int sv, int lk, String sN, String lN) {
        if (shRoot == null) return;
        shIcList.clear();
        if (sv == 1) { shIcList.add(BM_PATH, 0xFFFFFFFF, 0xFFFFFFFF); shIcList.add(BM_CHECK, 0, 0xFF212121); }
        else { shIcList.add(BM_PATH, 0, 0xFFFFFFFF); shIcList.add(BM_PLUS, 0, 0xFFFFFFFF); }
        shLbl1.setText(sv == 1 ? "Remove from My List" : "Add to My List");
        shPill(shN1, sN, sv == 1, 0xFFE5B93C);
        shIcLike.clear(); shIcLike.add(lk == 1 ? SH_HEART_ON : SH_HEART, lk == 1 ? 0xFFFF3B5C : 0xFFFFFFFF, 0);
        
        shLbl2.setText(lk == 1 ? "Unlike" : "Like");
        shPill(shN2, lN, lk == 1, 0xFFFF3B5C);
    }
    private void shOpen(String title, int sv, int lk) {
        shBuild();
        if (shRoot == null) return;
        fvInst = this; sheetOn = true;
        shTitle.setText(title);
        shState(sv, lk, "", "");
        shRoot.setVisibility(View.VISIBLE);
        shSheet.setTranslationY(shSheet.getHeight() > 0 ? shSheet.getHeight() : px(300));
        shSheet.animate().translationY(0f).setDuration(180).start();
    }
    private void shHide() {
        sheetOn = false;
        if (shRoot != null) { shSheet.animate().cancel(); shRoot.setVisibility(View.GONE); }
    }
    @JavascriptInterface public void sheetOpen(final String title, final int sv, final int lk) {
        act.runOnUiThread(new Runnable() { @Override public void run() { try { shOpen(title, sv, lk); } catch (Throwable t) { } } });
    }
    @JavascriptInterface public void sheetState(final int sv, final int lk, final String sN, final String lN) {
        act.runOnUiThread(new Runnable() { @Override public void run() { try { if (sheetOn) shState(sv, lk, sN, lN); } catch (Throwable t) { } } });
    }
    @JavascriptInterface public void sheetClose() {
        act.runOnUiThread(new Runnable() { @Override public void run() { shHide(); } });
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
    private void fvNavApply() {
        if (rv == null) return;
        rv.setClipToPadding(false);
        rv.setPadding(rv.getPaddingLeft(), rv.getPaddingTop(), rv.getPaddingRight(), navPx);
        navShow = navHid ? 0f : 1f;
        applyNavClip();
        rv.post(new Runnable() { @Override public void run() { applyNavClip(); } });
    }


    private androidx.media3.exoplayer.ExoPlayer fvPlayer;
    private android.view.TextureView fvTex;
    private FrameLayout fvBtn;
    private PV fvIcon;
    private PlainVH fvHolder;
    private String fvPid = "", fvPending = "", fvCand = "";
    private long fvStart = 0, fvReq = 0, fvCandSince = 0, fvScrollAt = 0;
    private boolean fvMuted = true;
    private final java.util.HashSet<String> fvPlayed = new java.util.HashSet<String>();
    private static final String FV_ON = "M3 9v6h4l5 5V4L7 9H3zm13.5 3c0-1.77-1.02-3.29-2.5-4.03v8.05c1.48-.73 2.5-2.25 2.5-4.02zM14 3.23v2.06c2.89.86 5 3.54 5 6.71s-2.11 5.85-5 6.71v2.06c4.01-.91 7-4.49 7-8.77s-2.99-7.86-7-8.77z";
    private static final String FV_OFF = "M16.5 12c0-1.77-1.02-3.29-2.5-4.03v2.21l2.45 2.45c.03-.2.05-.41.05-.63zm2.5 0c0 .94-.2 1.82-.54 2.64l1.51 1.51C20.63 14.91 21 13.5 21 12c0-4.28-2.99-7.86-7-8.77v2.06c2.89.86 5 3.54 5 6.71zM4.27 3L3 4.27 7.73 9H3v6h4l5 5v-6.73l4.25 4.25c-.67.52-1.42.93-2.25 1.18v2.06c1.38-.31 2.63-.95 3.69-1.81L19.73 21 21 19.73l-9-9L4.27 3zM12 4L9.91 6.09 12 8.18V4z";
    private final Runnable fvTick = new Runnable() { @Override public void run() {
        fvCheck();
        if (rv != null && rv.getVisibility() == View.VISIBLE) rv.postDelayed(this, 150);
    } };
    private JSONObject fvThumb(Item it) {
        for (int i = 0; i < it.bx.length(); i++) { JSONObject b = it.bx.optJSONObject(i); if (b != null && b.has("im") && b.optDouble("w") >= 150) return b; }
        return null;
    }
    private void fvBuild() {
        androidx.media3.exoplayer.DefaultLoadControl lc = new androidx.media3.exoplayer.DefaultLoadControl.Builder().setBufferDurationsMs(1000, 4000, 100, 400).build();
        fvPlayer = new androidx.media3.exoplayer.ExoPlayer.Builder(act)
            .setMediaSourceFactory(new androidx.media3.exoplayer.source.DefaultMediaSourceFactory(NetFactory.getCached(act.getApplicationContext())))
            .setLoadControl(lc).build();
        fvPlayer.addListener(new androidx.media3.common.Player.Listener() {
            @Override public void onRenderedFirstFrame() {
                fvFit();
                if (fvTex != null) fvTex.animate().alpha(1f).setDuration(300).start();
                if (fvBtn != null) fvBtn.setVisibility(View.VISIBLE);
            }
            @Override public void onPlaybackStateChanged(int st) { if (st == androidx.media3.common.Player.STATE_ENDED) fvStop(); }
            @Override public void onPlayerError(androidx.media3.common.PlaybackException e) { fvStop(); }
        });
    }
    private void fvFit() {
        try {
            androidx.media3.common.VideoSize vs = fvPlayer.getVideoSize();
            android.view.TextureView t = fvTex;
            if (t == null) return;
            int vw = vs.width, vh = vs.height, W = t.getWidth(), H = t.getHeight();
            if (vw > 0 && vh > 0 && W > 0 && H > 0) {
                float sc = Math.max((float) W / vw, (float) H / vh);
                android.graphics.Matrix m = new android.graphics.Matrix();
                m.setScale(vw * sc / W, vh * sc / H, W / 2f, H / 2f);
                t.setTransform(m);
            }
        } catch (Throwable x) { }
    }
    private void fvIconSet() {
        if (fvIcon == null) return;
        fvIcon.ps.clear();
        try { fvIcon.ps.add(PathParser.createPathFromPathData(fvMuted ? FV_OFF : FV_ON)); } catch (Throwable t) { }
        fvIcon.invalidate();
    }
    private void fvStop() {
        fvPending = "";
        if (fvPlayer != null) { try { fvPlayer.stop(); fvPlayer.clearMediaItems(); if (fvTex != null) fvPlayer.clearVideoTextureView(fvTex); } catch (Throwable t) { } }
        if (fvHolder != null) {
            try {
                FrameLayout f = (FrameLayout) fvHolder.itemView;
                if (fvTex != null) f.removeView(fvTex);
                if (fvBtn != null) f.removeView(fvBtn);
            } catch (Throwable t) { }
        }
        fvHolder = null; fvTex = null; fvBtn = null; fvIcon = null; fvPid = "";
    }
    private void fvBegin(String id, String url, boolean muted) {
        fvStop();
        if (rv == null) return;
        PlainVH target = null; Item ti = null;
        for (int c = 0; c < rv.getChildCount(); c++) {
            RecyclerView.ViewHolder vh = rv.getChildViewHolder(rv.getChildAt(c));
            if (vh instanceof PlainVH) { Item x = ((PlainVH) vh).shownIt; if (x != null && id.equals(x.pv)) { target = (PlainVH) vh; ti = x; break; } }
        }
        if (target == null) return;
        JSONObject tb = fvThumb(ti);
        if (tb == null) return;
        if (fvPlayer == null) fvBuild();
        fvHolder = target; fvPid = id; fvMuted = muted; fvStart = android.os.SystemClock.uptimeMillis();
        FrameLayout f = (FrameLayout) target.itemView;
        int at = f.getChildCount();
        for (int i = 0; i < f.getChildCount(); i++) {
            View v = f.getChildAt(i);
            if (v instanceof ImageView && v.getLayoutParams() != null && v.getLayoutParams().width >= px(150)) { at = i + 1; break; }
        }
        fvTex = new android.view.TextureView(act);
        fvTex.setAlpha(0f);
        final float rad = dp(tb.optDouble("br", 12));
        fvTex.setClipToOutline(true);
        fvTex.setOutlineProvider(new ViewOutlineProvider() { @Override public void getOutline(View vw, Outline ol) { ol.setRoundRect(0, 0, vw.getWidth(), vw.getHeight(), rad); } });
        FrameLayout.LayoutParams tl = new FrameLayout.LayoutParams(px(tb.optDouble("w")), px(tb.optDouble("h")));
        tl.leftMargin = px(tb.optDouble("x")); tl.topMargin = px(tb.optDouble("y"));
        f.addView(fvTex, Math.min(at, f.getChildCount()), tl);
        FrameLayout btn = new FrameLayout(act);
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL); g.setColor(0x99000000);
        btn.setBackground(g);
        fvIcon = new PV(act); fvIcon.vb = 24f; fvIcon.fill = 0xFFFFFFFF;
        btn.addView(fvIcon, new FrameLayout.LayoutParams(px(17.6), px(17.6), Gravity.CENTER));
        FrameLayout.LayoutParams bl = new FrameLayout.LayoutParams(px(28.8), px(28.8));
        bl.leftMargin = px(tb.optDouble("x") + tb.optDouble("w") - 8 - 28.8); bl.topMargin = px(tb.optDouble("y") + 8);
        btn.setVisibility(View.INVISIBLE);
        btn.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View x) { js("window._ppFnPrev&&_ppFnPrev.mute()"); } });
        f.addView(btn, bl);
        fvBtn = btn;
        fvIconSet();
        fvPlayer.setVolume(muted ? 0f : 1f);
        fvPlayer.setVideoTextureView(fvTex);
        int hs = url.indexOf('#');
        fvPlayer.setMediaItem(androidx.media3.common.MediaItem.fromUri(hs >= 0 ? url.substring(0, hs) : url));
        fvPlayer.prepare();
        fvPlayer.setPlayWhenReady(true);
    }
    private void fvCheck() {
        topBtnSync();
        try {
            if (rv == null || rv.getVisibility() != View.VISIBLE) { if (fvHolder != null) fvStop(); return; }
            fpGone();
            
            if (fvHolder != null && fvTex != null && fvTex.getParent() == null) fvStop();
            long now = android.os.SystemClock.uptimeMillis();
            String best = ""; int bestTv = 0; float playRatio = -1f; boolean any = false; int warmN = 0;
            for (int c = 0; c < rv.getChildCount(); c++) {
                View v = rv.getChildAt(c);
                RecyclerView.ViewHolder vh = rv.getChildViewHolder(v);
                if (!(vh instanceof PlainVH)) continue;
                Item x = ((PlainVH) vh).shownIt;
                if (x == null || x.pv.length() == 0) continue;
                JSONObject tb = fvThumb(x);
                if (tb == null) continue;
                int top = v.getTop() + px(tb.optDouble("y")), bot = top + px(tb.optDouble("h"));
                int vis = Math.min(bot, rv.getHeight()) - Math.max(top, 0);
                float ratio = vis / (float) Math.max(1, bot - top);
                if (ratio >= 0.6f) any = true;
                if (x.pv.equals(fvPid)) playRatio = ratio;
                if (best.length() == 0 && ratio >= 0.6f && !fvPlayed.contains(x.pv)) { best = x.pv; bestTv = x.tv; }
                if (ratio > 0.1f && warmN < 2 && rv.getScrollState() == RecyclerView.SCROLL_STATE_IDLE && !fvWarm.contains(x.pv) && !fvPlayed.contains(x.pv)) { fvWarm.add(x.pv); warmN++; js("window._ppFnPrev&&_ppFnPrev.warm(" + JSONObject.quote(x.pv) + "," + x.tv + ")"); }
            }
            if (!any) { fvPlayed.clear(); fvWarm.clear(); }
            if (fvHolder != null) { if (playRatio < 0.5f) { fvPlayed.remove(fvPid); fvStop(); } else if (now - fvStart > 100000) fvStop(); return; }
            if (fvPending.length() > 0) { if (now - fvReq > 6000) fvPending = ""; return; }
            if (now - fvScrollAt < 150 || rv.getScrollState() != RecyclerView.SCROLL_STATE_IDLE) { fvCand = ""; return; }
            if (best.length() == 0) { fvCand = ""; return; }
            if (!best.equals(fvCand)) { fvCand = best; fvCandSince = now; return; }
            if (now - fvCandSince < 120) return;
            fvPending = best; fvReq = now; fvPlayed.add(best); fvCand = "";
            js("window._ppFnPrev&&_ppFnPrev.prev(" + JSONObject.quote(best) + "," + bestTv + ")");
        } catch (Throwable t) { }
    }
    @JavascriptInterface public void prevPlay(final String id, final String url, final int muted) {
        act.runOnUiThread(new Runnable() { @Override public void run() {
            try { if (!id.equals(fvPending)) return; fvPending = ""; fvBegin(id, url, muted == 1); } catch (Throwable t) { fvStop(); }
        } });
    }
    @JavascriptInterface public void prevFail(final String id, final int retry) {
        act.runOnUiThread(new Runnable() { @Override public void run() {
            if (id.equals(fvPending)) { fvPending = ""; if (retry == 1) fvPlayed.remove(id); }
        } });
    }
    @JavascriptInterface public void prevMuted(final int m) {
        act.runOnUiThread(new Runnable() { @Override public void run() {
            fvMuted = m == 1;
            if (fvPlayer != null) fvPlayer.setVolume(fvMuted ? 0f : 1f);
            fvIconSet();
        } });
    }


    private static class Item {
        String k = "", id = "", hsig = "";
        float h, gap, ox, cw;
        boolean more;
        JSONArray bx;
        JSONObject rp;
        String pv = ""; int tv = 0;
        ArrayList<JSONObject> cards = new ArrayList<JSONObject>();
        ArrayList<String> csig = new ArrayList<String>();
        Parcelable state;
        CardAdapter ca;
        Item(JSONObject o) throws Exception {
            k = o.optString("k"); id = o.optString("id");
            h = (float) o.optDouble("h", 0); gap = (float) o.optDouble("gap", 0);
            ox = (float) o.optDouble("ox", 0); cw = (float) o.optDouble("cw", 0);
            more = o.optInt("m") == 1;
            bx = o.optJSONArray("bx"); if (bx == null) bx = new JSONArray();
            rp = o.optJSONObject("rp");
            pv = o.optString("pv"); tv = o.optInt("tv");
            JSONArray ca2 = o.optJSONArray("cards");
            if (ca2 != null) for (int i = 0; i < ca2.length(); i++) { JSONObject c = ca2.getJSONObject(i); cards.add(c); csig.add(c.toString()); }
            hsig = bx.toString() + String.valueOf(rp) + h + "|" + gap + "|" + ox + "|" + cw;
        }
    }

    public FeedController(Activity a, WebView w) { act = a; web = w; }

    private float dp(double v) { return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, (float) v, act.getResources().getDisplayMetrics()); }
    private int px(double v) { return Math.round(dp(v)); }
    private void js(final String code) {
        web.post(new Runnable() { @Override public void run() { try { web.evaluateJavascript(code, null); } catch (Throwable t) { } } });
    }
    private void fail() { js("window._ppFn&&_ppFn.fail()"); }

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

    @JavascriptInterface public void data(final String json) {
        act.runOnUiThread(new Runnable() { @Override public void run() { try { applyData(new JSONObject(json)); } catch (Throwable t) { fail(); } } });
    }

    @JavascriptInterface public void show(final float top, final float h, final int color) {
        act.runOnUiThread(new Runnable() { @Override public void run() {
            try {
                ensure();
                rv.setBackgroundColor(0);
                FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) rv.getLayoutParams();
                lp.topMargin = px(top); lp.height = px(h);
                rv.setLayoutParams(lp);
                if (rv.getVisibility() != View.VISIBLE) { rv.animate().cancel(); rv.setAlpha(0f); rv.setVisibility(View.VISIBLE); rv.animate().alpha(1f).setStartDelay(40).setDuration(140).start(); }
                rv.removeCallbacks(fvTick); rv.postDelayed(fvTick, 500);
                navPx = px(color);
                js("window._ppFeedNatOn=true;try{_faPause()}catch(e){}");
                fvNavApply();
            } catch (Throwable t) { fail(); }
        } });
    }

    @JavascriptInterface public void hide() {
        act.runOnUiThread(new Runnable() { @Override public void run() { if (rv != null) { rv.setVisibility(View.GONE); if (fvPid.length() > 0) fvPlayed.remove(fvPid); fvStop(); shHide(); try { com.bumptech.glide.Glide.get(act).trimMemory(android.content.ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN); } catch (Throwable t) { } topBtnSync(); if (navAnim != null) navAnim.cancel(); navShow = 1f; rv.setClipBounds(null);  } if (navHid) { navHid = false; js("window._ppNavHome2&&_ppNavHome2(0)"); } } });
    }

    private boolean topDragged = false;
    private FrameLayout topBtn;
    private void topBtnSync() {
        try {
            if (rv == null) return;
            boolean want = rv.getVisibility() == View.VISIBLE && flm != null && flm.findFirstVisibleItemPosition() > 2;
            if (topBtn == null) {
                if (!want || !(rv.getParent() instanceof FrameLayout)) return;
                FrameLayout b = new FrameLayout(act);
                GradientDrawable g = new GradientDrawable();
                g.setShape(GradientDrawable.OVAL); g.setColor(0xEB1B1B1B); g.setStroke(px(1), 0x33FFFFFF);
                b.setBackground(g);
                PV ic = new PV(act); ic.vb = 24f; ic.fill = 0xFFFFFFFF;
                try { ic.ps.add(PathParser.createPathFromPathData("M12 8l-6 6 1.41 1.41L12 10.83l4.59 4.58L18 14z")); } catch (Throwable t) { }
                b.addView(ic, new FrameLayout.LayoutParams(px(26), px(26), Gravity.CENTER));
                b.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View x) {
                    try { rv.stopScroll(); if (flm.findFirstVisibleItemPosition() > 10) rv.scrollToPosition(10); rv.smoothScrollToPosition(0); } catch (Throwable t) { }
                } });
                b.setVisibility(View.GONE);
                final int slop = android.view.ViewConfiguration.get(act).getScaledTouchSlop();
                b.setOnTouchListener(new View.OnTouchListener() {
                    float ox, oy, sx, sy; boolean drag;
                    @Override public boolean onTouch(View v, android.view.MotionEvent e) {
                        ViewGroup p = (ViewGroup) v.getParent();
                        int a = e.getActionMasked();
                        if (a == android.view.MotionEvent.ACTION_DOWN) {
                            sx = e.getRawX(); sy = e.getRawY(); ox = v.getX() - sx; oy = v.getY() - sy; drag = false;
                            v.animate().scaleX(0.92f).scaleY(0.92f).setDuration(80).start();
                            if (p != null) p.requestDisallowInterceptTouchEvent(true);
                            return true;
                        }
                        if (a == android.view.MotionEvent.ACTION_MOVE) {
                            if (!drag && Math.abs(e.getRawX() - sx) + Math.abs(e.getRawY() - sy) > slop) { drag = true; topDragged = true; }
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
                ((FrameLayout) rv.getParent()).addView(b, new FrameLayout.LayoutParams(px(44), px(44), Gravity.BOTTOM | Gravity.END));
                topBtn = b;
            }
            FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) topBtn.getLayoutParams();
            int bm = navPx + px(16), rm = px(14);
            if (!topDragged && (lp.bottomMargin != bm || lp.rightMargin != rm)) { lp.bottomMargin = bm; lp.rightMargin = rm; topBtn.setLayoutParams(lp); }
            int vs = want ? View.VISIBLE : View.GONE;
            if (topBtn.getVisibility() != vs) topBtn.setVisibility(vs);
        } catch (Throwable t) { }
    }
    private void ensure() {
        if (rv != null) return;
        fonts();
        try { com.bumptech.glide.Glide.get(act).setMemoryCategory(com.bumptech.glide.MemoryCategory.LOW); } catch (Throwable t) { }
        rv = new FeedRv(act);
        flm = new LinearLayoutManager(act);
        rv.setLayoutManager(flm);
        rv.setOverScrollMode(View.OVER_SCROLL_NEVER);
        rv.setItemAnimator(null);
        rv.setItemViewCacheSize(4);
        rv.setHasFixedSize(true);
        try { rv.getRecycledViewPool().setMaxRecycledViews(0, 10); } catch (Throwable t) { }
        rv.setTag("ppFeedRv2");
        ad = new Adapter();
        rv.setAdapter(ad);
        rv.setVisibility(View.GONE);
        rv.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override public void onScrolled(RecyclerView r, int dx, int dy) {
                if (dy <= 0) return;
                if (flm.findLastVisibleItemPosition() >= items.size() - 5) {
                    long n = System.currentTimeMillis();
                    if (n - lastMore > 1500) { lastMore = n; js("window._ppFn&&_ppFn.more()"); }
                }
            }
        });
        ViewGroup par = (ViewGroup) web.getParent();
        rv.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override public void onScrolled(RecyclerView r, int dx, int dy) {
                float d = r.getResources().getDisplayMetrics().density;
                fvScrollAt = android.os.SystemClock.uptimeMillis();
                boolean hideNav;
                if (!r.canScrollVertically(-1)) hideNav = false;
                else if (dy >= 3 * d) hideNav = true;
                else if (dy <= -3 * d) hideNav = false;
                else return;
                if (hideNav != navHid) { navHid = hideNav; animNav(!hideNav); js("window._ppNavHome2&&_ppNavHome2(" + (hideNav ? 1 : 0) + ")"); }
            }
        });
        par.addView(rv, par.indexOfChild(web) + 1, new FrameLayout.LayoutParams(-1, px(300)));
    }

    private void applyData(JSONObject o) throws Exception {
        ensure();
        JSONArray ia = o.getJSONArray("items");
        int oldN = items.size();
        ArrayList<Item> ni = new ArrayList<Item>();
        ArrayList<Integer> changed = new ArrayList<Integer>();
        int from = o.optInt("from", 0); if (from > oldN) { js("window._ppFn&&_ppFn.resync()"); return; } boolean append = from + ia.length() >= oldN; for (int z = 0; z < from; z++) ni.add(items.get(z));
        for (int j = 0; j < ia.length(); j++) { final int i = from + j;
            Item n = new Item(ia.getJSONObject(j));
            Item old = null;
            if (i < oldN) {
                Item x = items.get(i);
                if (x.id.equals(n.id) && x.k.equals(n.k)) old = x; else append = false;
            }
            if (old == null) {
                for (Item y : items) { if (y.id.equals(n.id) && y.k.equals(n.k)) { n.state = y.state; break; } }
                ni.add(n);
                continue;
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
        items.clear(); items.addAll(ni);
        if (!append) ad.notifyDataSetChanged();
        else {
            for (Integer p : changed) ad.notifyItemChanged(p);
            if (ni.size() > oldN) ad.notifyItemRangeInserted(oldN, ni.size() - oldN);
        }
        if (o.optInt("rs") == 1 && rv != null) rv.scrollToPosition(0);
    }

    private static String glyph(String n) {
        if ("arrow_forward".equals(n)) return "M12 4l-1.41 1.41L16.17 11H4v2h12.17l-5.58 5.59L12 20l8-8z";
        if ("lock".equals(n)) return "M18 8h-1V6c0-2.76-2.24-5-5-5S7 3.24 7 6v2H6c-1.1 0-2 .9-2 2v10c0 1.1.9 2 2 2h12c1.1 0 2-.9 2-2V10c0-1.1-.9-2-2-2zm-6 9c-1.1 0-2-.9-2-2s.9-2 2-2 2 .9 2 2-.9 2-2 2zm3.1-9H8.9V6c0-1.71 1.39-3.1 3.1-3.1 1.71 0 3.1 1.39 3.1 3.1v2z";
        return null;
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

    private View makeBox(JSONObject b) throws Exception {
        View v;
        if (b.has("im")) {
            ImageView iv = new ImageView(act);
            boolean crop = b.optInt("oc", 1) == 1;
            iv.setScaleType(crop ? ImageView.ScaleType.CENTER_CROP : ImageView.ScaleType.FIT_CENTER);
            int bw = Math.max(1, px(b.optDouble("w"))), bh = Math.max(1, px(b.optDouble("h")));
            final float rad = dp(b.optDouble("br", 0));
            if (rad > 0f) {
                iv.setClipToOutline(true);
                iv.setOutlineProvider(new ViewOutlineProvider() {
                    @Override public void getOutline(View vw, Outline ol) { ol.setRoundRect(0, 0, vw.getWidth(), vw.getHeight(), rad); }
                });
            }
            double fl = b.optDouble("f", 1);
            if (fl < 1) { int gg = (int) Math.round(fl * 255); iv.setColorFilter(new LightingColorFilter(0xFF000000 | (gg << 16) | (gg << 8) | gg, 0)); }
            RequestBuilder<android.graphics.drawable.Drawable> rb = Glide.with(act).load(b.getString("im")).override(bw, bh).format(bw >= px(150) ? com.bumptech.glide.load.DecodeFormat.PREFER_RGB_565 : com.bumptech.glide.load.DecodeFormat.PREFER_ARGB_8888);
            if (crop) rb = rb.centerCrop();
            rb.into(iv);
            v = iv;
        } else if (b.has("sv") || b.has("gl")) {
            if (b.has("sv")) {
                PV pv = new PV(act);
                JSONArray ps = b.getJSONArray("sv");
                for (int i = 0; i < ps.length(); i++) { try { pv.ps.add(PathParser.createPathFromPathData(ps.getString(i))); } catch (Throwable t) { } }
                pv.vb = (float) b.optDouble("vb", 24); pv.fill = b.optInt("f"); pv.stroke = b.optInt("s"); pv.sw = (float) b.optDouble("sw", 0);
                v = pv;
            } else {
                String name = b.optString("gl");
                String d = glyph(name);
                if (d != null) {
                    PV pv = new PV(act);
                    pv.ps.add(PathParser.createPathFromPathData(d));
                    pv.fill = b.optInt("c");
                    v = pv;
                } else if (msym != null && name.length() > 0) {
                    TextView t = new TextView(act);
                    t.setIncludeFontPadding(false);
                    t.setTypeface(msym);
                    t.setText(name);
                    t.setTextSize(TypedValue.COMPLEX_UNIT_DIP, (float) b.optDouble("fs", 24));
                    t.setTextColor(b.optInt("c", 0xFFFFFFFF));
                    t.setGravity(Gravity.CENTER);
                    t.setSingleLine(true);
                    t.setFontFeatureSettings("'liga' 1");
                    v = t;
                } else return null;
            }
        } else if (b.has("t")) {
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
            v = t;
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
                @Override public void onClick(View x) { js("window._ppFn&&_ppFn.act(" + JSONObject.quote(a) + "," + JSONObject.quote(ar) + ")"); }
            });
        }
        return v;
    }

    private void clearImgs(ViewGroup f) {
        for (int i = 0; i < f.getChildCount(); i++) {
            View c = f.getChildAt(i);
            if (c instanceof ImageView) { try { Glide.with(act).clear(c); } catch (Throwable t) { } }
        }
    }

    private void addBoxes(FrameLayout f, JSONArray bx) {
        for (int i = 0; i < bx.length(); i++) {
            try {
                JSONObject b = bx.getJSONObject(i);
                View v = makeBox(b);
                if (v == null) continue;
                int w = px(b.optDouble("w")), h = px(b.optDouble("h"));
                if (b.has("t") && b.optInt("ml", 1) <= 1 && b.optInt("el") != 1) w += px(3);
                FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(w, h);
                lp.leftMargin = px(b.optDouble("x")); lp.topMargin = px(b.optDouble("y"));
                f.addView(v, lp);
            } catch (Throwable t) { }
        }
    }

    private class Adapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
        @Override public int getItemViewType(int p) { String k = items.get(p).k; return k.equals("r") ? 1 : k.equals("h") ? 2 : 0; }
        @Override public int getItemCount() { return items.size(); }
        @Override public RecyclerView.ViewHolder onCreateViewHolder(ViewGroup parent, int t) {
            if (t == 1) return new RowVH();
            if (t == 2) return new ChipsVH();
            return new PlainVH();
        }
        @Override public void onBindViewHolder(RecyclerView.ViewHolder h, int p) {
            Item it = items.get(p);
            RecyclerView.LayoutParams lp = new RecyclerView.LayoutParams(-1, px(it.h));
            lp.topMargin = px(it.gap);
            lp.leftMargin = px(it.ox);
            ViewGroup.LayoutParams ol = h.itemView.getLayoutParams();
            if (!(ol instanceof RecyclerView.LayoutParams) || ol.height != lp.height || ((RecyclerView.LayoutParams) ol).topMargin != lp.topMargin || ((RecyclerView.LayoutParams) ol).leftMargin != lp.leftMargin) h.itemView.setLayoutParams(lp);
            if (h instanceof RowVH) ((RowVH) h).bind(it);
            else if (h instanceof ChipsVH) ((ChipsVH) h).bind(it);
            else ((PlainVH) h).bind(it);
        }
        @Override public void onViewRecycled(RecyclerView.ViewHolder h) { if (h == fvHolder) fvStop(); if (h instanceof RowVH) ((RowVH) h).save(); }
    }

    private class PlainVH extends RecyclerView.ViewHolder {
        PlainVH() { super(new FrameLayout(act)); }
        Item shownIt; String shownSig = "";
        void bind(Item it) {
            if (shownIt == it && it.hsig.equals(shownSig)) return;
            shownIt = it; shownSig = it.hsig;
            FrameLayout f = (FrameLayout) itemView; clearImgs(f); f.removeAllViews(); addBoxes(f, it.bx);
        }
    }

    private class ChipsVH extends RecyclerView.ViewHolder {
        final FrameLayout inner;
        ChipsVH() {
            super(new HorizontalScrollView(act));
            HorizontalScrollView hs = (HorizontalScrollView) itemView;
            hs.setHorizontalScrollBarEnabled(false);
            hs.setOverScrollMode(View.OVER_SCROLL_NEVER);
            inner = new FrameLayout(act);
            hs.addView(inner, new FrameLayout.LayoutParams(px(100), -1));
        }
        void bind(Item it) {
            clearImgs(inner); inner.removeAllViews(); addBoxes(inner, it.bx);
            ViewGroup.LayoutParams lp = inner.getLayoutParams(); lp.width = px(it.cw); inner.setLayoutParams(lp);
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
                    Item it = cur;
                    if (it == null || !it.more || dx <= 0) return;
                    if (lm.findLastVisibleItemPosition() >= it.cards.size() - 3) {
                        long n = System.currentTimeMillis();
                        if (n - last > 1200) { last = n; js("window._ppFn&&_ppFn.fpmore(" + JSONObject.quote(it.id.substring(2)) + ")"); }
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

    private class CardVH extends RecyclerView.ViewHolder {
        CardVH() { super(new FrameLayout(act)); }
        void bind(Item it, JSONObject c) {
            FrameLayout f = (FrameLayout) itemView;
            JSONObject rp = it.rp;
            RecyclerView.LayoutParams lp = new RecyclerView.LayoutParams(px(rp.optDouble("cw")), px(rp.optDouble("ch")));
            lp.rightMargin = px(rp.optDouble("g"));
            f.setLayoutParams(lp);
            clearImgs(f);
            f.removeAllViews();
            JSONArray bx = c.optJSONArray("bx");
            if (bx != null) addBoxes(f, bx);
        }
    }
}
