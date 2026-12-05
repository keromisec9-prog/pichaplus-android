package com.pichaplus.app;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.LightingColorFilter;
import android.graphics.Outline;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.webkit.JavascriptInterface;
import android.webkit.WebView;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.bumptech.glide.Glide;
import java.util.ArrayList;
import org.json.JSONArray;
import org.json.JSONObject;

public class FeedController {
    private final Activity act;
    private final WebView web;
    private RecyclerView rv;
    private LinearLayoutManager lm;
    private Adapter ad;
    private final ArrayList<Row> rows = new ArrayList<Row>();
    private JSONObject sty = new JSONObject();
    private boolean light = false;
    private long lastMore = 0;
    private volatile int posIdx = 0;
    private volatile float posOff = 0f;
    private long lastSync = 0, lastVis = 0;
    private float accDy = 0f;
    private int px(float v) { return Math.round(dp(v)); }
    private int headPx = 0;
    private int lastSc = -1;
    private int bgCol = 0xFF0F0F0F;
    private FrameLayout hdrBox;
    private ImageView hdrImg;
    private final Runnable snapRun = new Runnable() { @Override public void run() { if (rv != null && rv.getVisibility() == View.VISIBLE) snapHead(); } };
    @JavascriptInterface public void head(final int h) { headPx = Math.round(dp(h)); }
    private void snapHead() {
        if (hdrBox != null) hdrBox.setVisibility(View.GONE);
        if (true) return;
        try {
            if (rv == null || headPx <= 0 || web.getWidth() <= 0) { if (hdrBox != null) hdrBox.setVisibility(View.GONE); return; }
            FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) rv.getLayoutParams();
            android.graphics.Bitmap b = android.graphics.Bitmap.createBitmap(web.getWidth(), headPx, android.graphics.Bitmap.Config.ARGB_8888);
            android.graphics.Canvas c = new android.graphics.Canvas(b);
            c.translate(0, -(lp.topMargin - web.getTop()));
            web.draw(c);
            ViewGroup par = (ViewGroup) web.getParent();
            if (hdrBox == null) {
                hdrBox = new FrameLayout(act);
                hdrBox.setTag("ppFeedHd");
                hdrImg = new ImageView(act);
                hdrImg.setScaleType(ImageView.ScaleType.FIT_XY);
                hdrBox.addView(hdrImg, new FrameLayout.LayoutParams(-1, headPx));
                par.addView(hdrBox, par.indexOfChild(rv) + 1, new FrameLayout.LayoutParams(-1, headPx));
            }
            FrameLayout.LayoutParams hl = (FrameLayout.LayoutParams) hdrBox.getLayoutParams();
            hl.topMargin = lp.topMargin; hl.height = headPx;
            hdrBox.setLayoutParams(hl);
            ViewGroup.LayoutParams il = hdrImg.getLayoutParams(); il.height = headPx; hdrImg.setLayoutParams(il);
            hdrImg.setImageBitmap(b);
            hdrImg.setTranslationY(-Math.min(Math.max(accDy, 0f), (float) headPx));
            hdrBox.setVisibility(View.VISIBLE);
        } catch (Throwable t) { if (hdrBox != null) hdrBox.setVisibility(View.GONE); }
    }
    private void fitTex() {
        try {
            if (pv == null || pvTex == null) return;
            androidx.media3.common.VideoSize vs = pv.getVideoSize();
            android.view.TextureView t = pvTex;
            int vw = vs.width, vh = vs.height, W = t.getWidth(), H = t.getHeight();
            if (vw <= 0 || vh <= 0 || W <= 0 || H <= 0) return;
            float sc = Math.max((float) W / vw, (float) H / vh);
            android.graphics.Matrix m = new android.graphics.Matrix();
            m.setScale(vw * sc / W, vh * sc / H, W / 2f, H / 2f);
            t.setTransform(m);
        } catch (Throwable e) { }
    }
    private String visSig = "";
    private androidx.media3.exoplayer.ExoPlayer pv;
    private android.view.TextureView pvTex;
    private ImageView pvMuteV;
    private int pvPos = -1, pvMuted = 1;
    private final Runnable visRun = new Runnable() { @Override public void run() { reportVis(); } };

    private void reportVis() {
        if (rv == null || rv.getVisibility() != View.VISIBLE) return;
        StringBuilder sb = new StringBuilder("["), sg = new StringBuilder();
        int a = lm.findFirstVisibleItemPosition(), z = lm.findLastVisibleItemPosition();
        android.graphics.Rect r = new android.graphics.Rect();
        for (int p = a; p >= 0 && p <= z; p++) {
            View v = lm.findViewByPosition(p);
            if (!(v instanceof ViewGroup)) continue;
            View box = ((ViewGroup) v).getChildAt(0);
            int h = box.getHeight();
            if (h <= 0 || !box.getGlobalVisibleRect(r)) continue;
            float ratio = Math.min(1f, r.height() / (float) h);
            float q = ratio >= 0.99f ? 1f : ratio >= 0.75f ? 0.75f : ratio >= 0.6f ? 0.6f : ratio >= 0.5f ? 0.5f : ratio >= 0.25f ? 0.25f : 0f;
            if (q <= 0f) continue;
            if (sb.length() > 1) sb.append(',');
            sb.append('[').append(p).append(',').append(q).append(']');
            sg.append(p).append(':').append(q).append(';');
        }
        sb.append(']');
        String sig = sg.toString();
        if (sig.equals(visSig)) return;
        visSig = sig;
        js("window._ppNfPrev&&_ppNfPrev.vis(" + sb + ")");
    }

    private void muteIcon(ImageView m) {
        if (m != null) m.setImageResource(pvMuted == 1 ? android.R.drawable.ic_lock_silent_mode : android.R.drawable.ic_lock_silent_mode_off);
    }

    private void pvBuild() {
        androidx.media3.exoplayer.DefaultLoadControl lc = new androidx.media3.exoplayer.DefaultLoadControl.Builder().setBufferDurationsMs(2000, 8000, 300, 800).build();
        pv = new androidx.media3.exoplayer.ExoPlayer.Builder(act)
            .setMediaSourceFactory(new androidx.media3.exoplayer.source.DefaultMediaSourceFactory(NetFactory.getCached(act.getApplicationContext())))
            .setLoadControl(lc).build();
        pv.addListener(new androidx.media3.common.Player.Listener() {
            @Override public void onRenderedFirstFrame() {
                fitTex();
                if (pvTex != null) pvTex.animate().alpha(1f).setDuration(400).start();
                if (pvMuteV != null) { muteIcon(pvMuteV); pvMuteV.setVisibility(View.VISIBLE); }
            }
            @Override public void onPlaybackStateChanged(int st) {
                if (st == androidx.media3.common.Player.STATE_ENDED && pvPos >= 0) js("window._ppNfPrev&&_ppNfPrev.ended(" + pvPos + ")");
            }
            @Override public void onPlayerError(androidx.media3.common.PlaybackException e) {
                if (pvPos >= 0) js("window._ppNfPrev&&_ppNfPrev.err(" + pvPos + ")");
            }
        });
    }

    private void pvStopInternal() {
        pvPos = -1;
        if (pv != null) {
            try { pv.stop(); pv.clearMediaItems(); if (pvTex != null) pv.clearVideoTextureView(pvTex); } catch (Throwable t) { }
        }
        if (pvTex != null) { pvTex.animate().cancel(); pvTex.setAlpha(0f); }
        if (pvMuteV != null) pvMuteV.setVisibility(View.GONE);
        pvTex = null; pvMuteV = null;
    }

    @JavascriptInterface public void pvPlay(final int pos, final String url, final int muted) {
        act.runOnUiThread(new Runnable() { @Override public void run() {
            try {
                if (rv == null) return;
                RecyclerView.ViewHolder vh = rv.findViewHolderForAdapterPosition(pos);
                if (!(vh instanceof VH)) { js("window._ppNfPrev&&_ppNfPrev.miss()"); return; }
                VH h = (VH) vh;
                pvStopInternal();
                if (pv == null) pvBuild();
                pvPos = pos; pvTex = h.tex; pvMuteV = h.mute; pvMuted = muted;
                pv.setVolume(muted == 1 ? 0f : 1f);
                pv.setVideoTextureView(h.tex);
                int hs = url.indexOf('#');
                pv.setMediaItem(androidx.media3.common.MediaItem.fromUri(hs >= 0 ? url.substring(0, hs) : url));
                pv.prepare();
                pv.setPlayWhenReady(true);
            } catch (Throwable t) { js("window._ppNfPrev&&_ppNfPrev.err(" + pos + ")"); }
        } });
    }

    @JavascriptInterface public void pvStop() {
        act.runOnUiThread(new Runnable() { @Override public void run() { pvStopInternal(); } });
    }

    @JavascriptInterface public void pvMute(final int m) {
        act.runOnUiThread(new Runnable() { @Override public void run() {
            pvMuted = m;
            if (pv != null) pv.setVolume(m == 1 ? 0f : 1f);
            muteIcon(pvMuteV);
        } });
    }

    @JavascriptInterface public void pvReplay() {
        act.runOnUiThread(new Runnable() { @Override public void run() {
            if (pv != null && pvPos >= 0) { pv.seekTo(0); pv.play(); }
        } });
    }

    private void syncY() {
        if (rv == null) return;
        int y = Math.round(accDy / act.getResources().getDisplayMetrics().density);
        js("window._ppNfY=" + y + ";try{window._ppNfStep&&_ppNfStep(" + y + ");window._ppBttSched&&_ppBttSched()}catch(e){}");
    }

    @JavascriptInterface public void top() {
        act.runOnUiThread(new Runnable() { @Override public void run() {
            if (rv == null) return;
            if (lm.findFirstVisibleItemPosition() > 8) rv.scrollToPosition(8);
            rv.smoothScrollToPosition(0);
        } });
    }

    private static class Row { String img, badge, title, meta, ini, av; float pct; boolean locked; JSONArray fp; }

    public FeedController(Activity a, WebView w) { act = a; web = w; }

    private float dp(float v) { return v * act.getResources().getDisplayMetrics().density; }
    private float sf(String k, float d) { return (float) sty.optDouble(k, d); }
    private boolean sb(String k, boolean d) { return sty.optBoolean(k, d); }
    private int sc(String k, int d) { try { return Color.parseColor(sty.optString(k)); } catch (Throwable t) { return d; } }

    private void js(final String code) {
        web.post(new Runnable() { @Override public void run() { try { web.evaluateJavascript(code, null); } catch (Throwable t) { } } });
    }

    private ArrayList<Row> parse(String json) {
        ArrayList<Row> out = new ArrayList<Row>();
        try {
            JSONArray a = new JSONArray(json);
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                Row r = new Row();
                r.img = o.optString("i"); r.badge = o.optString("b"); r.title = o.optString("n");
                r.meta = o.optString("m"); r.ini = o.optString("t");
                r.pct = (float) o.optDouble("p", 0); r.locked = o.optInt("l", 0) == 1; r.av = o.optString("a"); r.fp = o.optJSONArray("f");
                out.add(r);
            }
        } catch (Throwable t) { }
        return out;
    }

    @JavascriptInterface public boolean available() { return true; }

    @JavascriptInterface public String pos() { return posIdx + "," + posOff; }

    @JavascriptInterface public void style(final String json) {
        act.runOnUiThread(new Runnable() { @Override public void run() {
            try { sty = new JSONObject(json); } catch (Throwable t) { sty = new JSONObject(); }
            if (rv != null) { ad = new Adapter(); rv.setAdapter(ad); }
        } });
    }

    @JavascriptInterface public void rows(final String json, final int mode) {
        final ArrayList<Row> n = parse(json);
        act.runOnUiThread(new Runnable() { @Override public void run() {
            try {
                if (rv == null) build();
                if (mode == 0) { pvStopInternal(); visSig = ""; js("window._ppNfPrev&&_ppNfPrev.reset()"); rv.removeCallbacks(snapRun); rv.postDelayed(snapRun, 600); }
                rv.postDelayed(visRun, 400);
                if (mode == 0) {
                    rows.clear(); rows.addAll(n); ad.notifyDataSetChanged();
                    rv.scrollToPosition(0); posIdx = 0; posOff = 0f; accDy = 0f; lastSc = -1; js("window._ppNfSc&&_ppNfSc(0)");
                } else if (mode == 1) {
                    int s = rows.size(); rows.addAll(n); ad.notifyItemRangeInserted(s, n.size());
                } else if (n.size() == rows.size()) {
                    rows.clear(); rows.addAll(n); ad.notifyItemRangeChanged(0, n.size());
                }
            } catch (Throwable t) { }
        } });
    }

    @JavascriptInterface public void show(final float top, final float h, final int color) {
        act.runOnUiThread(new Runnable() { @Override public void run() {
            try {
                if (rv == null) build();
                boolean old = light; int oldBg = bgCol;
                light = ((Color.red(color) * 299 + Color.green(color) * 587 + Color.blue(color) * 114) / 1000) > 140;
                bgCol = color; rv.setBackgroundColor(headPx > 0 ? 0 : color);
                rv.setPadding(0, headPx, 0, Math.round(dp(8)));
                FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-1, Math.round(dp(h)));
                lp.topMargin = Math.round(dp(top));
                rv.setLayoutParams(lp);
                rv.setVisibility(View.VISIBLE);
                accDy = 0;
                snapHead();
                lastSc = -1;
                js("window._ppNfOn=1;window._ppNfY=0;try{_faHide()}catch(e){}");
                visSig = ""; rv.postDelayed(visRun, 350);
                if ((old != light || oldBg != color) && ad != null) ad.notifyDataSetChanged();
            } catch (Throwable t) { }
        } });
    }

    @JavascriptInterface public void hide() {
        act.runOnUiThread(new Runnable() { @Override public void run() {
            if (rv != null) rv.setVisibility(View.GONE);
            if (hdrBox != null) hdrBox.setVisibility(View.GONE);
            pvStopInternal(); visSig = "";
            js("window._ppNfOn=0;window._ppNfY=null;try{window._ppBttSched&&_ppBttSched()}catch(e){};try{typeof _faResume==='function'&&_faResume()}catch(e){}");
        } });
    }

    private void build() {
        rv = new RecyclerView(act);
        rv.setTag("ppFeedRv");
        lm = new LinearLayoutManager(act);
        rv.setLayoutManager(lm);
        rv.setItemAnimator(null);
        rv.setOverScrollMode(View.OVER_SCROLL_NEVER);
        rv.setItemViewCacheSize(6);
        rv.setHasFixedSize(true);
        rv.setClipToPadding(false);
        rv.setPadding(0, 0, 0, Math.round(dp(8)));
        ad = new Adapter();
        rv.setAdapter(ad);
        rv.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override public void onScrolled(RecyclerView r, int dx, int dy) {
                accDy += dy; if (!r.canScrollVertically(-1)) accDy = 0;
                if (hdrImg != null) hdrImg.setTranslationY(-Math.min(Math.max(accDy, 0f), (float) headPx));
                if (headPx > 0) {
                    int t = Math.round(Math.min(Math.max(accDy, 0f), (float) headPx) / act.getResources().getDisplayMetrics().density);
                    if (t != lastSc) { lastSc = t; js("window._ppNfSc&&_ppNfSc(" + t + ")"); }
                }
                int p = lm.findFirstVisibleItemPosition();
                if (p < 0) return;
                View v = lm.findViewByPosition(p);
                posIdx = p;
                posOff = v == null ? 0f : (headPx - v.getTop()) / act.getResources().getDisplayMetrics().density;
                long n = android.os.SystemClock.uptimeMillis();
                if (n - lastSync > 120) { lastSync = n; syncY(); }
                if (n - lastVis > 250) { lastVis = n; reportVis(); }
            }
            @Override public void onScrollStateChanged(RecyclerView r, int st) {
                if (st == RecyclerView.SCROLL_STATE_IDLE) { syncY(); reportVis(); }
            }
        });
        final GestureDetector gd = new GestureDetector(act, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onFling(MotionEvent a, MotionEvent b, float vx, float vy) {
                if (a == null) return false;
                float d = act.getResources().getDisplayMetrics().density;
                if (a.getX() < 24 * d || a.getX() > rv.getWidth() - 24 * d) return false;
                if (Math.abs(vx) > Math.abs(vy) * 1.5f && Math.abs(vx) > 1500f) {
                    js("try{_ppNf.leave()}catch(e){};try{window._ppNatFeedGo(" + (vx < 0 ? -1 : 1) + ")}catch(e){}");
                }
                return false;
            }
        });
        rv.addOnItemTouchListener(new RecyclerView.SimpleOnItemTouchListener() {
            private MotionEvent down;
            private boolean fwd, hdr, skipFwd;
            private void toWeb(MotionEvent e) {
                MotionEvent m = MotionEvent.obtain(e);
                m.offsetLocation(rv.getLeft() - web.getLeft(), rv.getTop() - web.getTop());
                try { web.dispatchTouchEvent(m); } catch (Throwable t) { }
                m.recycle();
            }
            @Override public boolean onInterceptTouchEvent(RecyclerView r, MotionEvent e) {
                int a = e.getActionMasked();
                if (a == MotionEvent.ACTION_DOWN) {
                    if (down != null) down.recycle();
                    down = MotionEvent.obtain(e);
                    fwd = false;
                    hdr = headPx > 0 && e.getY() < headPx - Math.min(Math.max(accDy, 0f), (float) headPx);
                    if (hdr) { fwd = true; toWeb(e); return true; }
                    skipFwd = false;
                    View cv = r.findChildViewUnder(e.getX(), e.getY());
                    if (cv != null) {
                        RecyclerView.ViewHolder vh = r.getChildViewHolder(cv);
                        if (vh instanceof VH) {
                            VH v2 = (VH) vh;
                            if (v2.fpb != null && v2.fpb.getVisibility() == View.VISIBLE && e.getY() >= cv.getTop() + v2.fpb.getTop()) skipFwd = true;
                        }
                    }
                    return false;
                }
                if (a == MotionEvent.ACTION_MOVE && down != null && !fwd && !skipFwd) {
                    float d = act.getResources().getDisplayMetrics().density;
                    float dx = e.getRawX() - down.getRawX(), dy = e.getRawY() - down.getRawY();
                    float rx = down.getRawX();
                    float wy = down.getY() + rv.getTop() - web.getTop();
                    boolean edge = rx < 28 * d || rx > web.getWidth() - 28 * d || wy > web.getHeight() - 90 * d;
                    boolean horiz = !edge && Math.abs(dx) > 8 * d && Math.abs(dx) > Math.abs(dy) * 1.2f;
                    boolean pull = !rv.canScrollVertically(-1) && dy > 8 * d && Math.abs(dy) > Math.abs(dx);
                    if (horiz || pull) {
                        fwd = true;
                        toWeb(down);
                        toWeb(e);
                        return true;
                    }
                }
                if (a == MotionEvent.ACTION_UP && hdr && down != null && !fwd) {
                    float d2 = act.getResources().getDisplayMetrics().density;
                    if (Math.abs(e.getRawX() - down.getRawX()) < 10 * d2 && Math.abs(e.getRawY() - down.getRawY()) < 10 * d2) {
                        float sy = Math.max(accDy, 0f);
                        MotionEvent m1 = MotionEvent.obtain(down), m2 = MotionEvent.obtain(e);
                        m1.offsetLocation(rv.getLeft() - web.getLeft(), rv.getTop() - web.getTop() + sy);
                        m2.offsetLocation(rv.getLeft() - web.getLeft(), rv.getTop() - web.getTop() + sy);
                        try { web.dispatchTouchEvent(m1); web.dispatchTouchEvent(m2); } catch (Throwable t) { }
                        m1.recycle(); m2.recycle();
                    }
                    hdr = false;
                }
                return false;
            }
            @Override public void onTouchEvent(RecyclerView r, MotionEvent e) {
                if (!fwd) return;
                toWeb(e);
                int a = e.getActionMasked();
                if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) fwd = false;
            }
        });
        rv.setVisibility(View.GONE);
        ((ViewGroup) web.getParent()).addView(rv, new FrameLayout.LayoutParams(-1, 1));
    }

    private static class VH extends RecyclerView.ViewHolder {
        ImageView thumb;
        TextView av, badge, title, meta, dots;
        View prog;
        android.view.TextureView tex;
        ImageView mute;
        int boxW;
        ImageView avImg;
        LinearLayout fpb, fpl;
        VH(View v) { super(v); }
    }

    private class Adapter extends RecyclerView.Adapter<VH> {
        @Override public VH onCreateViewHolder(ViewGroup parent, int viewType) {
            int pad = Math.round(dp(sf("pad", 12)));
            int w = parent.getWidth() - 2 * pad;
            if (w <= 0) w = act.getResources().getDisplayMetrics().widthPixels - 2 * pad;
            LinearLayout root = new LinearLayout(act);
            root.setOrientation(LinearLayout.VERTICAL);
            root.setLayoutParams(new RecyclerView.LayoutParams(-1, -2));
            root.setPadding(pad, 0, pad, Math.round(dp(sf("gap", 18))));

            FrameLayout box = new FrameLayout(act);
            GradientDrawable ph = new GradientDrawable();
            ph.setColor(sc("thumbBg", 0xFF1B1B1B));
            box.setBackground(ph);
            box.setOutlineProvider(new ViewOutlineProvider() {
                @Override public void getOutline(View v, Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), dp(sf("radius", 14))); }
            });
            box.setClipToOutline(true);
            ImageView th = new ImageView(act);
            th.setScaleType(ImageView.ScaleType.CENTER_CROP);
            box.addView(th, new FrameLayout.LayoutParams(-1, -1));
            final android.view.TextureView tex = new android.view.TextureView(act);
            tex.setAlpha(0f);
            box.addView(tex, new FrameLayout.LayoutParams(-1, -1));
            TextView badge = new TextView(act);
            badge.setTextColor(0xFFFFFFFF);
            badge.setTextSize(TypedValue.COMPLEX_UNIT_SP, sf("badgeSp", 12));
            badge.setTypeface(Typeface.DEFAULT_BOLD);
            badge.setPadding(Math.round(dp(7)), Math.round(dp(3)), Math.round(dp(7)), Math.round(dp(3)));
            GradientDrawable bb = new GradientDrawable();
            bb.setColor(sc("badgeBg", 0xB3000000));
            bb.setCornerRadius(dp(6));
            badge.setBackground(bb);
            FrameLayout.LayoutParams bl = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.END);
            bl.setMargins(0, 0, Math.round(dp(8)), Math.round(dp(10)));
            box.addView(badge, bl);
            View prog = new View(act);
            prog.setBackgroundColor(sc("progColor", 0xFFE0B22C));
            box.addView(prog, new FrameLayout.LayoutParams(0, Math.round(dp(3)), Gravity.BOTTOM | Gravity.START));
            final ImageView mu = new ImageView(act);
            int mp = Math.round(dp(5));
            mu.setPadding(mp, mp, mp, mp);
            GradientDrawable mb = new GradientDrawable();
            mb.setShape(GradientDrawable.OVAL);
            mb.setColor(0x99000000);
            mu.setBackground(mb);
            mu.setColorFilter(0xFFFFFFFF);
            mu.setVisibility(View.GONE);
            mu.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { js("window._ppNfPrev&&_ppNfPrev.mute()"); } });
            FrameLayout.LayoutParams mlp = new FrameLayout.LayoutParams(Math.round(dp(29)), Math.round(dp(29)), Gravity.TOP | Gravity.END);
            mlp.setMargins(0, Math.round(dp(8)), Math.round(dp(6)), 0);
            box.addView(mu, mlp);
            root.addView(box, new LinearLayout.LayoutParams(-1, Math.round(w * sf("ratio", 0.5625f))));

            LinearLayout row = new LinearLayout(act);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, Math.round(dp(10)), 0, 0);
            TextView av = new TextView(act);
            av.setGravity(Gravity.CENTER);
            av.setTextColor(0xFFFFFFFF);
            av.setTypeface(Typeface.DEFAULT_BOLD);
            av.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            GradientDrawable ab = new GradientDrawable();
            ab.setShape(GradientDrawable.OVAL);
            ab.setColor(sc("avatarBg", 0xFF2A2A2A));
            av.setBackground(ab);
            int as = Math.round(dp(sf("avatar", 38)));
            final ImageView avi = new ImageView(act);
            avi.setScaleType(ImageView.ScaleType.CENTER_CROP);
            avi.setOutlineProvider(new ViewOutlineProvider() { @Override public void getOutline(View v, Outline o) { o.setOval(0, 0, v.getWidth(), v.getHeight()); } });
            avi.setClipToOutline(true);
            avi.setVisibility(View.GONE);
            FrameLayout avf = new FrameLayout(act);
            avf.addView(av, new FrameLayout.LayoutParams(-1, -1));
            avf.addView(avi, new FrameLayout.LayoutParams(-1, -1));
            if (as > 0) row.addView(avf, new LinearLayout.LayoutParams(as, as));
            LinearLayout col = new LinearLayout(act);
            col.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(0, -2, 1f);
            cl.leftMargin = as > 0 ? Math.round(dp(10)) : 0;
            TextView title = new TextView(act);
            title.setTextSize(TypedValue.COMPLEX_UNIT_SP, sf("titleSp", 15));
            title.setTypeface(Typeface.DEFAULT_BOLD);
            title.setMaxLines((int) sf("titleLines", 2));
            title.setEllipsize(TextUtils.TruncateAt.END);
            TextView meta = new TextView(act);
            meta.setTextSize(TypedValue.COMPLEX_UNIT_SP, sf("metaSp", 13));
            meta.setMaxLines(1);
            meta.setEllipsize(TextUtils.TruncateAt.END);
            col.addView(title);
            col.addView(meta);
            row.addView(col, cl);
            TextView dots = new TextView(act);
            dots.setText("\u22EE");
            dots.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
            dots.setGravity(Gravity.CENTER);
            dots.setPadding(Math.round(dp(10)), Math.round(dp(4)), Math.round(dp(2)), Math.round(dp(4)));
            if (sb("dots", true)) row.addView(dots);
            root.addView(row, new LinearLayout.LayoutParams(-1, -2));
            LinearLayout fpb = new LinearLayout(act);
            fpb.setOrientation(LinearLayout.VERTICAL);
            fpb.setVisibility(View.GONE);
            fpb.setPadding(0, px(22), 0, 0);
            LinearLayout fph = new LinearLayout(act);
            fph.setGravity(Gravity.CENTER_VERTICAL);
            TextView fpt = new TextView(act);
            fpt.setText("Featured Profiles");
            fpt.setTypeface(Typeface.DEFAULT_BOLD);
            fpt.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
            fph.addView(fpt);
            TextView fpg = new TextView(act);
            fpg.setText("SPONSORED");
            fpg.setTextSize(TypedValue.COMPLEX_UNIT_SP, 8);
            fpg.setTextColor(0x66AAAAAA);
            fpg.setPadding(px(4), 0, px(4), 0);
            GradientDrawable fgb = new GradientDrawable();
            fgb.setCornerRadius(dp(4)); fgb.setStroke(1, 0x30AAAAAA);
            fpg.setBackground(fgb);
            LinearLayout.LayoutParams fgl = new LinearLayout.LayoutParams(-2, -2);
            fgl.leftMargin = px(8);
            fph.addView(fpg, fgl);
            fpb.addView(fph);
            android.widget.HorizontalScrollView fps = new android.widget.HorizontalScrollView(act);
            fps.setHorizontalScrollBarEnabled(false);
            fps.setOverScrollMode(View.OVER_SCROLL_NEVER);
            LinearLayout fpl = new LinearLayout(act);
            fps.addView(fpl, new FrameLayout.LayoutParams(-2, -2));
            LinearLayout.LayoutParams fsl = new LinearLayout.LayoutParams(-1, -2);
            fsl.topMargin = px(8);
            fpb.addView(fps, fsl);
            root.addView(fpb, new LinearLayout.LayoutParams(-1, -2));

            final VH h = new VH(root);
            h.thumb = th; h.av = av; h.badge = badge; h.title = title; h.meta = meta; h.dots = dots; h.fpb = fpb; h.fpl = fpl; h.prog = prog; h.tex = tex; h.mute = mu; h.boxW = w; h.avImg = avi;
            View.OnClickListener open = new View.OnClickListener() {
                @Override public void onClick(View v) { int p = h.getAdapterPosition(); if (p >= 0) js("window._ppNf&&_ppNf.tap(" + p + ",0)"); }
            };
            View.OnClickListener more = new View.OnClickListener() {
                @Override public void onClick(View v) { int p = h.getAdapterPosition(); if (p >= 0) js("window._ppNf&&_ppNf.tap(" + p + ",1)"); }
            };
            box.setOnClickListener(open);
            col.setOnClickListener(open);
            av.setOnClickListener(open);
            dots.setOnClickListener(more);
            return h;
        }

        @Override public void onBindViewHolder(VH h, int pos) {
            Row it = rows.get(pos);
            if (h.tex != pvTex) { h.tex.setAlpha(0f); h.mute.setVisibility(View.GONE); }
            int fg = light ? 0xFF111111 : 0xFFFFFFFF;
            int sub = light ? 0xFF555555 : 0xFF9A9A9A;
            h.itemView.setBackgroundColor(bgCol);
            h.title.setTextColor(fg);
            h.dots.setTextColor(fg);
            h.meta.setTextColor(sub);
            h.title.setText(it.title);
            h.meta.setText(it.meta);
            h.av.setText(it.ini);
            if (it.av.length() > 0) { h.avImg.setVisibility(View.VISIBLE); Glide.with(h.avImg).load(it.av).override(Math.round(dp(76)), Math.round(dp(76))).centerCrop().into(h.avImg); }
            else { Glide.with(h.avImg).clear(h.avImg); h.avImg.setVisibility(View.GONE); }
            if (sb("badge", true) && it.badge.length() > 0) { h.badge.setText(it.badge); h.badge.setVisibility(View.VISIBLE); } else h.badge.setVisibility(View.GONE);
            ViewGroup.LayoutParams pl = h.prog.getLayoutParams();
            pl.width = Math.round(h.boxW * it.pct / 100f);
            h.prog.setLayoutParams(pl);
            h.prog.setVisibility(sb("progress", true) && it.pct > 0 ? View.VISIBLE : View.GONE);
            h.thumb.setColorFilter(it.locked ? new LightingColorFilter(0xFF666666, 0) : null);
            if (it.img.length() > 0) Glide.with(h.thumb).load(it.img).override(h.boxW, Math.round(h.boxW * sf("ratio", 0.5625f))).centerCrop().diskCacheStrategy(com.bumptech.glide.load.engine.DiskCacheStrategy.RESOURCE).into(h.thumb); else Glide.with(h.thumb).clear(h.thumb);
            bindFp(h, it, fg);
            if (pos >= rows.size() - 3) {
                long n = System.currentTimeMillis();
                if (n - lastMore > 1500) { lastMore = n; js("window._ppNf&&_ppNf.more()"); }
            }
        }

        @Override public void onViewRecycled(VH h) { if (h.tex != null && h.tex == pvTex) pvStopInternal(); }

        private void bindFp(VH h, Row it, int fg) {
            if (h.fpb == null) return;
            if (it.fp == null || it.fp.length() == 0) { h.fpb.setVisibility(View.GONE); return; }
            h.fpb.setVisibility(View.VISIBLE);
            ((TextView) ((LinearLayout) h.fpb.getChildAt(0)).getChildAt(0)).setTextColor(fg);
            h.fpl.removeAllViews();
            int cw = Math.round((h.boxW - dp(30)) / 3.5f);
            for (int i = 0; i < it.fp.length(); i++) {
                JSONObject p = it.fp.optJSONObject(i);
                if (p == null) continue;
                final String u = p.optString("u");
                String nm = p.optString("n");
                LinearLayout c = new LinearLayout(act);
                c.setOrientation(LinearLayout.VERTICAL);
                c.setGravity(Gravity.CENTER_HORIZONTAL);
                c.setPadding(px(6), px(12), px(6), px(9));
                GradientDrawable cb = new GradientDrawable();
                cb.setColor(light ? 0xFFFFFFFF : 0xFF161616);
                cb.setCornerRadius(dp(14));
                cb.setStroke(Math.max(1, px(0.5f)), light ? 0x26000000 : 0x1FFFFFFF);
                c.setBackground(cb);
                FrameLayout af = new FrameLayout(act);
                af.setPadding(px(2), px(2), px(2), px(2));
                GradientDrawable ring = new GradientDrawable();
                ring.setShape(GradientDrawable.OVAL);
                ring.setColor(0xFF2A2A2A);
                ring.setStroke(px(2), 0xFFEEB32A);
                af.setBackground(ring);
                TextView ai0 = new TextView(act);
                ai0.setText(nm.length() > 0 ? nm.substring(0, 1).toUpperCase() : "");
                ai0.setGravity(Gravity.CENTER);
                ai0.setTextColor(0xFFFFFFFF);
                ai0.setTypeface(Typeface.DEFAULT_BOLD);
                ai0.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 22);
                af.addView(ai0, new FrameLayout.LayoutParams(-1, -1));
                String au = p.optString("a");
                if (au.length() > 0) {
                    ImageView ai = new ImageView(act);
                    ai.setScaleType(ImageView.ScaleType.CENTER_CROP);
                    ai.setOutlineProvider(new ViewOutlineProvider() { @Override public void getOutline(View v, Outline o) { o.setOval(0, 0, v.getWidth(), v.getHeight()); } });
                    ai.setClipToOutline(true);
                    af.addView(ai, new FrameLayout.LayoutParams(-1, -1));
                    Glide.with(ai).load(au).override(px(116), px(116)).centerCrop().into(ai);
                }
                c.addView(af, new LinearLayout.LayoutParams(px(58), px(58)));
                LinearLayout nr = new LinearLayout(act);
                nr.setGravity(Gravity.CENTER_VERTICAL);
                TextView nt = new TextView(act);
                nt.setText(nm);
                nt.setTextColor(fg);
                nt.setTypeface(Typeface.DEFAULT_BOLD);
                nt.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12);
                nt.setSingleLine(true);
                nt.setEllipsize(TextUtils.TruncateAt.END);
                nt.setMaxWidth(cw - px(36));
                nr.addView(nt);
                if (p.optInt("v") == 1) {
                    TextView tk = new TextView(act);
                    tk.setText("\u2713");
                    tk.setTextColor(0xFFFFFFFF);
                    tk.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 8);
                    tk.setGravity(Gravity.CENTER);
                    GradientDrawable tg = new GradientDrawable();
                    tg.setShape(GradientDrawable.OVAL);
                    tg.setColor(0xFF1D9BF0);
                    tk.setBackground(tg);
                    LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(px(13), px(13));
                    tl.leftMargin = px(5);
                    nr.addView(tk, tl);
                }
                LinearLayout.LayoutParams nrl = new LinearLayout.LayoutParams(-2, -2);
                nrl.topMargin = px(8);
                c.addView(nr, nrl);
                int tc = p.optInt("t");
                String[] lines = new String[] { tc + (tc == 1 ? " title" : " titles"), p.optString("fl") };
                for (int k = 0; k < 2; k++) {
                    if (lines[k].length() == 0) continue;
                    TextView ct = new TextView(act);
                    ct.setText(lines[k]);
                    ct.setTextColor(light ? 0xFF111111 : 0xFF9A9A9A);
                    ct.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 10.5f);
                    ct.setSingleLine(true);
                    LinearLayout.LayoutParams ctl = new LinearLayout.LayoutParams(-2, -2);
                    ctl.topMargin = px(1);
                    c.addView(ct, ctl);
                }
                if (p.optInt("s") != 1) {
                    final TextView fb = new TextView(act);
                    fb.setGravity(Gravity.CENTER);
                    fb.setIncludeFontPadding(false);
                    fb.setPadding(0, px(5), 0, px(5));
                    fb.setTypeface(Typeface.DEFAULT_BOLD);
                    fb.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 11);
                    final boolean[] on = new boolean[] { p.optInt("d") == 1 };
                    final Runnable paint = new Runnable() { @Override public void run() {
                        GradientDrawable fbg = new GradientDrawable();
                        fbg.setCornerRadius(dp(8));
                        fbg.setColor(0x59000000);
                        fbg.setStroke(px(1), on[0] ? 0x4DFFFFFF : 0xFFEEB32A);
                        fb.setTextColor(on[0] ? 0xFFCCCCCC : 0xFFEEB32A);
                        fb.setText(on[0] ? "Following" : "Follow");
                        fb.setBackground(fbg);
                    } };
                    paint.run();
                    fb.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) {
                        on[0] = !on[0]; paint.run();
                        js("window._ppNf&&_ppNf.fp(" + JSONObject.quote(u) + ",1)");
                    } });
                    LinearLayout.LayoutParams fl = new LinearLayout.LayoutParams(-1, -2);
                    fl.topMargin = px(7);
                    c.addView(fb, fl);
                }
                c.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) {
                    js("window._ppNf&&_ppNf.fp(" + JSONObject.quote(u) + ",0)");
                } });
                LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(cw, -1);
                cp.rightMargin = px(10);
                h.fpl.addView(c, cp);
            }
        }

        @Override public int getItemCount() { return rows.size(); }
    }
}
