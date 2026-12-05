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
    private long lastSync = 0;

    private void syncY() {
        if (rv == null) return;
        int y = Math.round(rv.computeVerticalScrollOffset() / act.getResources().getDisplayMetrics().density);
        js("window._ppNfY=" + y + ";try{window._ppNfStep&&_ppNfStep(" + y + ");window._ppBttSched&&_ppBttSched()}catch(e){}");
    }

    @JavascriptInterface public void top() {
        act.runOnUiThread(new Runnable() { @Override public void run() {
            if (rv == null) return;
            if (lm.findFirstVisibleItemPosition() > 8) rv.scrollToPosition(8);
            rv.smoothScrollToPosition(0);
        } });
    }

    private static class Row { String img, badge, title, meta, ini; float pct; boolean locked; }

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
                r.pct = (float) o.optDouble("p", 0); r.locked = o.optInt("l", 0) == 1;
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
                if (mode == 0) {
                    rows.clear(); rows.addAll(n); ad.notifyDataSetChanged();
                    rv.scrollToPosition(0); posIdx = 0; posOff = 0f;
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
                boolean old = light;
                light = ((Color.red(color) * 299 + Color.green(color) * 587 + Color.blue(color) * 114) / 1000) > 140;
                rv.setBackgroundColor(color);
                FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-1, Math.round(dp(h)));
                lp.topMargin = Math.round(dp(top));
                rv.setLayoutParams(lp);
                rv.setVisibility(View.VISIBLE);
                js("window._ppNfOn=1;window._ppNfY=0");
                if (old != light && ad != null) ad.notifyDataSetChanged();
            } catch (Throwable t) { }
        } });
    }

    @JavascriptInterface public void hide() {
        act.runOnUiThread(new Runnable() { @Override public void run() {
            if (rv != null) rv.setVisibility(View.GONE);
            js("window._ppNfOn=0;window._ppNfY=null;try{window._ppBttSched&&_ppBttSched()}catch(e){}");
        } });
    }

    private void build() {
        rv = new RecyclerView(act);
        rv.setTag("ppFeedRv");
        lm = new LinearLayoutManager(act);
        rv.setLayoutManager(lm);
        rv.setItemAnimator(null);
        rv.setOverScrollMode(View.OVER_SCROLL_NEVER);
        rv.setItemViewCacheSize(4);
        rv.setClipToPadding(false);
        rv.setPadding(0, 0, 0, Math.round(dp(8)));
        ad = new Adapter();
        rv.setAdapter(ad);
        rv.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override public void onScrolled(RecyclerView r, int dx, int dy) {
                int p = lm.findFirstVisibleItemPosition();
                if (p < 0) return;
                View v = lm.findViewByPosition(p);
                posIdx = p;
                posOff = v == null ? 0f : -v.getTop() / act.getResources().getDisplayMetrics().density;
                long n = android.os.SystemClock.uptimeMillis();
                if (n - lastSync > 80) { lastSync = n; syncY(); }
            }
            @Override public void onScrollStateChanged(RecyclerView r, int st) {
                if (st == RecyclerView.SCROLL_STATE_IDLE) syncY();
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
            private boolean fwd;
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
                    return false;
                }
                if (a == MotionEvent.ACTION_MOVE && down != null && !fwd) {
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
        int boxW;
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
            if (as > 0) row.addView(av, new LinearLayout.LayoutParams(as, as));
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

            final VH h = new VH(root);
            h.thumb = th; h.av = av; h.badge = badge; h.title = title; h.meta = meta; h.dots = dots; h.prog = prog; h.boxW = w;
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
            int fg = light ? 0xFF111111 : 0xFFFFFFFF;
            int sub = light ? 0xFF555555 : 0xFF9A9A9A;
            h.title.setTextColor(fg);
            h.dots.setTextColor(fg);
            h.meta.setTextColor(sub);
            h.title.setText(it.title);
            h.meta.setText(it.meta);
            h.av.setText(it.ini);
            if (sb("badge", true) && it.badge.length() > 0) { h.badge.setText(it.badge); h.badge.setVisibility(View.VISIBLE); } else h.badge.setVisibility(View.GONE);
            ViewGroup.LayoutParams pl = h.prog.getLayoutParams();
            pl.width = Math.round(h.boxW * it.pct / 100f);
            h.prog.setLayoutParams(pl);
            h.prog.setVisibility(sb("progress", true) && it.pct > 0 ? View.VISIBLE : View.GONE);
            h.thumb.setColorFilter(it.locked ? new LightingColorFilter(0xFF666666, 0) : null);
            if (it.img.length() > 0) Glide.with(h.thumb).load(it.img).into(h.thumb); else Glide.with(h.thumb).clear(h.thumb);
            if (pos >= rows.size() - 3) {
                long n = System.currentTimeMillis();
                if (n - lastMore > 1500) { lastMore = n; js("window._ppNf&&_ppNf.more()"); }
            }
        }

        @Override public int getItemCount() { return rows.size(); }
    }
}
