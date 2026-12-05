package com.pichaplus.app;

import android.app.Activity;
import android.graphics.Color;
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
    private Adapter ad;
    private final ArrayList<String[]> items = new ArrayList<String[]>();
    private boolean light = false;
    private long lastMore = 0;
    private JSONObject sty = new JSONObject();
    private String styKey = "";
    private float sf(String k, float d) { return (float) sty.optDouble(k, d); }
    private boolean sb(String k, boolean d) { return sty.optBoolean(k, d); }
    private int sc(String k, int d) { try { return Color.parseColor(sty.optString(k)); } catch (Throwable t) { return d; } }

    public FeedController(Activity a, WebView w) { act = a; web = w; }

    private float dp(float v) { return v * act.getResources().getDisplayMetrics().density; }

    private void js(final String code) {
        web.post(new Runnable() { @Override public void run() { try { web.evaluateJavascript(code, null); } catch (Throwable t) { } } });
    }

    private void parse(String json) {
        items.clear();
        try {
            JSONArray a = new JSONArray(json);
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                items.add(new String[]{ o.optString("i"), o.optString("b"), o.optString("n"), o.optString("m"), o.optString("p"), o.optString("a") });
            }
        } catch (Throwable t) { }
    }

    @JavascriptInterface public boolean available() { return true; }

    @JavascriptInterface public void show(final float top, final float h, final int color, final String json, final String style) {
        act.runOnUiThread(new Runnable() { @Override public void run() {
            try {
                if (rv == null) build();
                if (style != null && style.length() > 2 && !style.equals(styKey)) {
                    styKey = style;
                    try { sty = new JSONObject(style); } catch (Throwable t) { sty = new JSONObject(); }
                    ad = new Adapter(); rv.setAdapter(ad);
                }
                light = ((Color.red(color) * 299 + Color.green(color) * 587 + Color.blue(color) * 114) / 1000) > 140;
                rv.setBackgroundColor(color);
                if (json != null && json.length() > 2) {
                    int oldN = items.size();
                    String oldFirst = oldN == 0 ? "" : items.get(0)[2];
                    parse(json);
                    String newFirst = items.isEmpty() ? "" : items.get(0)[2];
                    if (oldN > 0 && oldFirst.equals(newFirst) && items.size() > oldN) {
                        ad.notifyItemRangeInserted(oldN, items.size() - oldN);
                    } else {
                        ad.notifyDataSetChanged();
                        if (!oldFirst.equals(newFirst)) rv.scrollToPosition(0);
                    }
                }
                FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-1, Math.round(dp(h)));
                lp.topMargin = Math.round(dp(top));
                rv.setLayoutParams(lp);
                rv.setVisibility(View.VISIBLE);
            } catch (Throwable t) { }
        } });
    }

    @JavascriptInterface public void hide() {
        act.runOnUiThread(new Runnable() { @Override public void run() { if (rv != null) rv.setVisibility(View.GONE); } });
    }

    private void build() {
        rv = new RecyclerView(act);
        rv.setLayoutManager(new LinearLayoutManager(act));
        rv.setItemAnimator(null);
        rv.setOverScrollMode(View.OVER_SCROLL_NEVER);
        rv.setItemViewCacheSize(4);
        rv.setClipToPadding(false);
        rv.setPadding(0, 0, 0, Math.round(dp(8)));
        ad = new Adapter();
        rv.setAdapter(ad);
        final GestureDetector gd = new GestureDetector(act, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onFling(MotionEvent a, MotionEvent b, float vx, float vy) {
                if (Math.abs(vx) > Math.abs(vy) * 1.5f && Math.abs(vx) > 1500f) js("try{window._ppNatFeedGo(" + (vx < 0 ? -1 : 1) + ")}catch(e){}");
                return false;
            }
        });
        rv.addOnItemTouchListener(new RecyclerView.SimpleOnItemTouchListener() {
            @Override public boolean onInterceptTouchEvent(RecyclerView r, MotionEvent e) { gd.onTouchEvent(e); return false; }
        });
        rv.setVisibility(View.GONE);
        ((ViewGroup) web.getParent()).addView(rv, new FrameLayout.LayoutParams(-1, 1));
    }

    private static class VH extends RecyclerView.ViewHolder {
        ImageView thumb, av;
        TextView badge, title, meta, dots;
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
            ImageView av = new ImageView(act);
            av.setScaleType(ImageView.ScaleType.CENTER_CROP);
            GradientDrawable ab = new GradientDrawable();
            ab.setShape(GradientDrawable.OVAL);
            ab.setColor(0xFF2A2A2A);
            av.setBackground(ab);
            av.setOutlineProvider(ViewOutlineProvider.BACKGROUND);
            av.setClipToOutline(true);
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
                @Override public void onClick(View v) { int p = h.getAdapterPosition(); if (p >= 0) js("window._ppNfTap&&_ppNfTap(" + p + ",0)"); }
            };
            View.OnClickListener more = new View.OnClickListener() {
                @Override public void onClick(View v) { int p = h.getAdapterPosition(); if (p >= 0) js("window._ppNfTap&&_ppNfTap(" + p + ",1)"); }
            };
            box.setOnClickListener(open);
            col.setOnClickListener(open);
            av.setOnClickListener(open);
            dots.setOnClickListener(more);
            return h;
        }

        @Override public void onBindViewHolder(VH h, int pos) {
            String[] it = items.get(pos);
            int fg = light ? 0xFF111111 : 0xFFFFFFFF;
            int sub = light ? 0xFF555555 : 0xFF9A9A9A;
            h.title.setTextColor(fg);
            h.dots.setTextColor(fg);
            h.meta.setTextColor(sub);
            h.title.setText(it[2]);
            h.meta.setText(it[3]);
            if (sb("badge", true) && it[1].length() > 0) { h.badge.setText(it[1]); h.badge.setVisibility(View.VISIBLE); } else h.badge.setVisibility(View.GONE);
            float pct = 0;
            try { pct = Float.parseFloat(it[4].replace("%", "")); } catch (Throwable t) { }
            ViewGroup.LayoutParams pl = h.prog.getLayoutParams();
            pl.width = Math.round(h.boxW * pct / 100f);
            h.prog.setLayoutParams(pl);
            h.prog.setVisibility(sb("progress", true) && pct > 0 ? View.VISIBLE : View.GONE);
            if (it[0].length() > 0) Glide.with(h.thumb).load(it[0]).into(h.thumb); else Glide.with(h.thumb).clear(h.thumb);
            if (it[5].length() > 0) Glide.with(h.av).load(it[5]).into(h.av); else Glide.with(h.av).clear(h.av);
            if (pos >= items.size() - 3) {
                long n = System.currentTimeMillis();
                if (n - lastMore > 1500) { lastMore = n; js("window._ppNfMore&&_ppNfMore()"); }
            }
        }

        @Override public int getItemCount() { return items.size(); }
    }
}
