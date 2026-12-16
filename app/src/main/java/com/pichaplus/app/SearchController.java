package com.pichaplus.app;

import android.app.Activity;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.webkit.JavascriptInterface;
import android.webkit.WebView;
import android.widget.*;
import androidx.recyclerview.widget.*;
import com.bumptech.glide.Glide;
import org.json.*;

public class SearchController {
    private final Activity act;
    private final WebView web;
    private final float d;
    private RecyclerView pager;
    private final RecyclerView[] lists = new RecyclerView[4];
    private final JSONArray[] data = new JSONArray[4];
    private int page = 0, fg = 0xFFFFFFFF;

    public SearchController(Activity a, WebView w) { act = a; web = w; d = a.getResources().getDisplayMetrics().density; }
    private int px(float v) { return Math.round(v * d); }
    private void js(String s) { web.evaluateJavascript("window._srNat&&window._srNat." + s, null); }

    @JavascriptInterface public void show(final float top, final int p, final int bg, final int text, final String json) {
        act.runOnUiThread(new Runnable() { public void run() {
            try {
                fg = text;
                if (pager == null) build(p);
                if (pager == null) return;
                FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) pager.getLayoutParams();
                int t = web.getTop() + px(top);
                if (lp.topMargin != t) { lp.topMargin = t; pager.setLayoutParams(lp); }
                pager.setBackgroundColor(bg);
                if (json.length() > 0) {
                    JSONArray all = new JSONArray(json);
                    for (int i = 0; i < 4; i++) { data[i] = all.getJSONArray(i); lists[i].getAdapter().notifyDataSetChanged(); }
                }
                pager.setVisibility(View.VISIBLE);
            } catch (Exception e) { }
        }});
    }
    @JavascriptInterface public void select(final int p) {
        act.runOnUiThread(new Runnable() { public void run() {
            if (pager != null && p != page) { page = p; pager.smoothScrollToPosition(p); }
        }});
    }
    @JavascriptInterface public void hide() {
        act.runOnUiThread(new Runnable() { public void run() { if (pager != null) pager.setVisibility(View.GONE); }});
    }

    private void build(int start) {
        if (!(web.getParent() instanceof FrameLayout)) return;
        for (int i = 0; i < 4; i++) lists[i] = list(i);
        pager = new RecyclerView(act);
        final LinearLayoutManager lm = new LinearLayoutManager(act, RecyclerView.HORIZONTAL, false);
        pager.setLayoutManager(lm);
        pager.setAdapter(new RecyclerView.Adapter<RecyclerView.ViewHolder>() {
            public int getItemCount() { return 4; }
            public int getItemViewType(int i) { return i; }
            public RecyclerView.ViewHolder onCreateViewHolder(ViewGroup g, int i) {
                RecyclerView.ViewHolder h = new RecyclerView.ViewHolder(lists[i]) { };
                h.setIsRecyclable(false);
                return h;
            }
            public void onBindViewHolder(RecyclerView.ViewHolder h, int i) { }
        });
        pager.setItemViewCacheSize(4);
        final PagerSnapHelper snap = new PagerSnapHelper();
        snap.attachToRecyclerView(pager);
        pager.addOnScrollListener(new RecyclerView.OnScrollListener() {
            private boolean dragged;
            public void onScrollStateChanged(RecyclerView r, int s) {
                if (s == RecyclerView.SCROLL_STATE_DRAGGING) dragged = true;
                if (s != RecyclerView.SCROLL_STATE_IDLE || !dragged) return;
                dragged = false;
                View v = snap.findSnapView(lm);
                if (v != null) { page = lm.getPosition(v); js("page(" + page + ")"); }
            }
        });
        page = start;
        pager.scrollToPosition(start);
        ((FrameLayout) web.getParent()).addView(pager, new FrameLayout.LayoutParams(-1, -1));
    }

    private RecyclerView list(final int n) {
        RecyclerView r = new RecyclerView(act);
        r.setLayoutParams(new RecyclerView.LayoutParams(-1, -1));
        GridLayoutManager g = new GridLayoutManager(act, 3);
        g.setSpanSizeLookup(new GridLayoutManager.SpanSizeLookup() {
            public int getSpanSize(int i) { return data[n].optJSONObject(i).optString("k").equals("c") ? 1 : 3; }
        });
        r.setLayoutManager(g);
        r.addOnScrollListener(new RecyclerView.OnScrollListener() {
            public void onScrolled(RecyclerView v, int dx, int dy) {
                if (dy > 0) js("fold(true)");
                else if (dy < 0 && v.getScrollState() != RecyclerView.SCROLL_STATE_IDLE && !v.canScrollVertically(-1)) js("fold(false)");
            }
        });
        r.setAdapter(new Adapter() {
            JSONArray items() { return data[n]; }
        });
        return r;
    }

    private FrameLayout cell() {
        FrameLayout f = new FrameLayout(act);
        f.setPadding(px(1), px(1), px(1), px(1));
        ImageView img = new ImageView(act);
        img.setBackgroundColor(0xFF222222);
        f.addView(img, new FrameLayout.LayoutParams(-1, -1));
        TextView t = new TextView(act);
        t.setTextColor(0xFFFFFFFF);
        t.setTextSize(11);
        t.setShadowLayer(px(3), 0, 1, 0xFF000000);
        t.setPadding(px(6), px(3), px(6), px(3));
        f.addView(t, new FrameLayout.LayoutParams(-2, -2));
        return f;
    }

    @JavascriptInterface public void release() {
        act.runOnUiThread(new Runnable() { public void run() {
            if (pager == null) return;
            for (int i = 0; i < 4; i++) { if (lists[i] != null) lists[i].setAdapter(null); lists[i] = null; data[i] = null; }
            pager.setAdapter(null);
            ((ViewGroup) pager.getParent()).removeView(pager);
            pager = null;
            page = 0;
        }});
    }

    private abstract class Adapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
        abstract JSONArray items();
        public int getItemCount() { return items() == null ? 0 : items().length(); }
        public int getItemViewType(int i) {
            String k = items().optJSONObject(i).optString("k");
            return k.equals("c") ? 0 : k.equals("r") ? 1 : 2;
        }
        public RecyclerView.ViewHolder onCreateViewHolder(ViewGroup g, int type) {
            View v;
            if (type == 1) {
                RecyclerView row = new RecyclerView(act);
                row.setLayoutManager(new LinearLayoutManager(act, RecyclerView.HORIZONTAL, false));
                row.addOnItemTouchListener(new RecyclerView.SimpleOnItemTouchListener() {
                    public boolean onInterceptTouchEvent(RecyclerView r, MotionEvent e) {
                        if (e.getAction() == MotionEvent.ACTION_DOWN) r.getParent().requestDisallowInterceptTouchEvent(true);
                        return false;
                    }
                });
                v = row;
            } else if (type == 2) v = new TextView(act);
            else v = cell();
            v.setLayoutParams(new RecyclerView.LayoutParams(-1, -2));
            return new RecyclerView.ViewHolder(v) { };
        }
        public void onViewRecycled(RecyclerView.ViewHolder h) {
            if (h.itemView instanceof RecyclerView) ((RecyclerView) h.itemView).setAdapter(null);
            else if (h.itemView instanceof FrameLayout) Glide.with(act.getApplicationContext()).clear(((FrameLayout) h.itemView).getChildAt(0));
        }
        public void onBindViewHolder(RecyclerView.ViewHolder h, int i) {
            final JSONObject o = items().optJSONObject(i);
            if (getItemViewType(i) == 1) {
                final JSONArray cards = o.optJSONArray("items");
                ((RecyclerView) h.itemView).setAdapter(new Adapter() { JSONArray items() { return cards; } });
                return;
            }
            if (getItemViewType(i) == 2) {
                TextView t = (TextView) h.itemView;
                t.setText(o.optString("t"));
                t.setTextColor(0xFFF0A500);
                t.setTextSize(15);
                t.setPadding(px(14), px(14), px(14), px(14));
                t.setGravity(o.optString("k").equals("b") ? Gravity.CENTER : Gravity.START);
                t.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
                    if (o.has("a")) js("act('" + o.optString("a") + "')");
                }});
                return;
            }
            FrameLayout f = (FrameLayout) h.itemView;
            boolean inRow = o.has("w"), shorts = o.optInt("s") == 1;
            int screen = web.getWidth();
            int w = inRow ? Math.round(screen * (float) o.optDouble("w")) : screen / 3;
            int hh = shorts ? w * 4 / 3 : w * 3 / 2;
            f.setLayoutParams(new RecyclerView.LayoutParams(inRow ? w : -1, hh));
            Glide.with(act).load(o.optString("img")).format(com.bumptech.glide.load.DecodeFormat.PREFER_RGB_565)
                .override(w, hh).centerCrop().into((ImageView) f.getChildAt(0));
            TextView t = (TextView) f.getChildAt(1);
            t.setText(o.optString("t"));
            t.setVisibility(o.optString("t").length() > 0 ? View.VISIBLE : View.GONE);
            t.setLayoutParams(new FrameLayout.LayoutParams(-2, -2, shorts ? Gravity.BOTTOM | Gravity.START : Gravity.CENTER));
            GradientDrawable bg = null;
            if (!shorts) { bg = new GradientDrawable(); bg.setColor(0xB3000000); bg.setCornerRadius(px(4)); }
            t.setBackground(bg);
            f.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
                js("open(" + JSONObject.quote(o.optString("id")) + "," + o.optInt("s") + ")");
            }});
        }
    }
}
