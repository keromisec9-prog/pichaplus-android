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
                FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) box.getLayoutParams();
                int t = web.getTop() + px(top);
                if (lp.topMargin != t) { lp.topMargin = t; box.setLayoutParams(lp); }
                box.setBackgroundColor(bg); paint(p);
                if (json.length() > 0) {
                    JSONArray all = new JSONArray(json);
                    for (int i = 0; i < 4; i++) {
                        JSONArray o = data[i], n = all.getJSONArray(i);
                        data[i] = n;
                        RecyclerView.Adapter<?> ad = lists[i].getAdapter();
                        int a = o == null ? 0 : o.length(), b = n.length(), m = Math.min(a, b), s = 0, e = 0;
                        while (s < m && o.get(s).toString().equals(n.get(s).toString())) s++;
                        if (s == 0 && m > 0 && "h".equals(n.getJSONObject(0).optString("k"))) {
                            ad.notifyItemChanged(0);
                            s = 1;
                            while (s < m && o.get(s).toString().equals(n.get(s).toString())) s++;
                        }
                        while (e < m - s && o.get(a - 1 - e).toString().equals(n.get(b - 1 - e).toString())) e++;
                        if (a - s - e > 0) ad.notifyItemRangeRemoved(s, a - s - e);
                        if (b - s - e > 0) ad.notifyItemRangeInserted(s, b - s - e);
                    }
                }
                box.setVisibility(View.VISIBLE);
            } catch (Exception e) { }
        }});
    }
    @JavascriptInterface public void select(final int p) {
        act.runOnUiThread(new Runnable() { public void run() {
            if (pager != null && p != page) { page = p; pager.smoothScrollToPosition(p); }
        }});
    }
    @JavascriptInterface public void hide() {
        act.runOnUiThread(new Runnable() { public void run() { if (box != null) box.setVisibility(View.GONE); }});
    }

    private void build(int start) {
        if (!(web.getParent() instanceof FrameLayout)) return;
        for (int i = 0; i < 4; i++) lists[i] = list(i);
        pager = new Axis(2);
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
                if (v != null) { page = lm.getPosition(v); paint(page); js("page(" + page + ")"); }
            }
        });
        page = start;
        pager.scrollToPosition(start);
        box = new FrameLayout(act);
        box.addView(pager, new FrameLayout.LayoutParams(-1, -1));
        header = header();
        box.addView(header, new FrameLayout.LayoutParams(-1, px(104)));
        ((FrameLayout) web.getParent()).addView(box, new FrameLayout.LayoutParams(-1, -1));
    }

    private RecyclerView list(final int n) {
        RecyclerView r = new Axis(0);
        r.setLayoutParams(new RecyclerView.LayoutParams(-1, -1));
        GridLayoutManager g = new GridLayoutManager(act, 3);
        g.setSpanSizeLookup(new GridLayoutManager.SpanSizeLookup() {
            public int getSpanSize(int i) { return data[n].optJSONObject(i).optString("k").equals("c") ? 1 : 3; }
        });
        r.setLayoutManager(g);
        r.setItemAnimator(null);
        r.addItemDecoration(new RecyclerView.ItemDecoration() {
            public void getItemOffsets(android.graphics.Rect out, View v, RecyclerView list, RecyclerView.State st) {
                if (!"round".equals(v.getTag())) { out.setEmpty(); return; }
                int c = ((GridLayoutManager.LayoutParams) v.getLayoutParams()).getSpanIndex();
                out.set(px(16 - 8 * c), px(4), px(8 * c), px(4));
            }
        });
        r.setPadding(0, px(104), 0, 0);
        r.setClipToPadding(false);
        r.addOnScrollListener(new RecyclerView.OnScrollListener() {
            public void onScrolled(RecyclerView v, int dx, int dy) { if (n == page) sync(n); }
        });
        r.setAdapter(new Adapter() {
            JSONArray items() { return data[n]; }
        });
        return r;
    }

    private FrameLayout box;
    private android.widget.LinearLayout header;
    private final android.widget.LinearLayout[] chips = new android.widget.LinearLayout[4];
    private ImageView chipIcon;
    private String iconUrl = "";

    private android.widget.LinearLayout header() {
        android.widget.LinearLayout h = new android.widget.LinearLayout(act), tabs = new android.widget.LinearLayout(act), row = new android.widget.LinearLayout(act);
        h.setOrientation(android.widget.LinearLayout.VERTICAL);
        int side = Math.round(d * 14.5f);
        for (int i = 0; i < 2; i++) {
            final boolean top = i == 0;
            FrameLayout f = new FrameLayout(act);
            TextView t = new TextView(act);
            t.setText(top ? "Top" : "Users");
            t.setTextSize(16);
            t.setTypeface(null, android.graphics.Typeface.BOLD);
            t.setTextColor(top ? fg : 0xFF8A8A8A);
            t.setGravity(Gravity.CENTER);
            f.addView(t, new FrameLayout.LayoutParams(-1, -1));
            View line = new View(act);
            line.setBackgroundColor(top ? 0xFFE5B93C : 0x1FFFFFFF);
            f.addView(line, new FrameLayout.LayoutParams(-1, px(top ? 3 : 1), Gravity.BOTTOM));
            if (!top) f.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { js("act('users')"); }});
            tabs.addView(f, new android.widget.LinearLayout.LayoutParams(0, -1, 1));
        }
        tabs.setPadding(side, 0, side, 0);
        h.addView(tabs, new android.widget.LinearLayout.LayoutParams(-1, px(44)));
        String[] names = {"All", "Movies", "Series", "Shorts"};
        for (int i = 0; i < 4; i++) {
            final int n = i;
            android.widget.LinearLayout c = new android.widget.LinearLayout(act);
            c.setGravity(Gravity.CENTER);
            c.setPadding(px(16), 0, px(16), 0);
            if (i == 3) {
                chipIcon = new ImageView(act);
                android.widget.LinearLayout.LayoutParams ip = new android.widget.LinearLayout.LayoutParams(px(18), px(18));
                ip.rightMargin = px(5);
                c.addView(chipIcon, ip);
                if (iconUrl.length() > 0) Glide.with(act).load(iconUrl).into(chipIcon);
            }
            TextView t = new TextView(act);
            t.setText(names[i]);
            t.setTextSize(14);
            c.addView(t);
            c.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
                page = n; paint(n); pager.smoothScrollToPosition(n); js("page(" + n + ")");
            }});
            android.widget.LinearLayout.LayoutParams cp = new android.widget.LinearLayout.LayoutParams(-2, px(36));
            cp.rightMargin = px(8);
            row.addView(c, cp);
            chips[i] = c;
        }
        row.setPadding(side, 0, side, 0);
        android.widget.LinearLayout.LayoutParams rp = new android.widget.LinearLayout.LayoutParams(-1, px(36));
        rp.topMargin = px(14);
        h.addView(row, rp);
        return h;
    }

    private void paint(int p) {
        for (int i = 0; i < 4; i++) {
            GradientDrawable g = new GradientDrawable();
            g.setCornerRadius(px(18));
            if (i == p) g.setColor(0xFFF0A500); else g.setStroke(px(1), 0x66808080);
            chips[i].setBackground(g);
            ((TextView) chips[i].getChildAt(chips[i].getChildCount() - 1)).setTextColor(i == p ? 0xFF111111 : fg);
        }
        sync(p);
    }

    private void sync(int n) {
        if (header == null || lists[n] == null) return;
        int h = px(104);
        View v = lists[n].getLayoutManager().findViewByPosition(0);
        header.setTranslationY(v != null ? Math.max(-h, Math.min(0, v.getTop() - h)) : lists[n].canScrollVertically(-1) ? -h : 0);
    }

    @JavascriptInterface public void icon(final String url) {
        act.runOnUiThread(new Runnable() { public void run() {
            if (url.equals(iconUrl)) return;
            iconUrl = url;
            if (chipIcon != null) Glide.with(act).load(url).into(chipIcon);
        }});
    }

    private boolean onRow;

    private class Axis extends RecyclerView {
        private final int way;
        private float x, y;
        private int mine;
        Axis(int way) { super(act); this.way = way; }
        public boolean onInterceptTouchEvent(MotionEvent e) {
            int a = e.getActionMasked();
            if (a == MotionEvent.ACTION_DOWN) {
                x = e.getRawX(); y = e.getRawY(); mine = 0;
                if (way == 2) onRow = false;
                if (way == 1) onRow = true;
            } else if (a == MotionEvent.ACTION_MOVE) {
                if (mine == 0) {
                    float dx = Math.abs(e.getRawX() - x), dy = Math.abs(e.getRawY() - y);
                    if (Math.max(dx, dy) <= android.view.ViewConfiguration.get(act).getScaledTouchSlop()) return false;
                    boolean side = dx > dy * 1.5f;
                    mine = (way == 0 ? !side : side && !(way == 2 && onRow)) ? 1 : -1;
                }
                if (mine < 0) return false;
            }
            return super.onInterceptTouchEvent(e);
        }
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
            ((ViewGroup) box.getParent()).removeView(box); box = null; header = null;
            pager = null;
            page = 0;
        }});
    }

    private abstract class Adapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
        abstract JSONArray items();
        public int getItemCount() { return items() == null ? 0 : items().length(); }
        public int getItemViewType(int i) {
            String k = items().optJSONObject(i).optString("k");
            return k.equals("c") ? 0 : k.equals("r") ? 1 : k.equals("h") ? 2 : 3;
        }
        public RecyclerView.ViewHolder onCreateViewHolder(ViewGroup g, int type) {
            View v;
            if (type == 1) {
                RecyclerView row = new Axis(1);
                row.setLayoutManager(new LinearLayoutManager(act, RecyclerView.HORIZONTAL, false));
                v = row;
            } else if (type == 2) {
                android.widget.LinearLayout l = new android.widget.LinearLayout(act);
                l.setGravity(Gravity.CENTER_VERTICAL);
                l.addView(new TextView(act), new android.widget.LinearLayout.LayoutParams(0, -2, 1));
                l.addView(new TextView(act), new android.widget.LinearLayout.LayoutParams(-2, -2));
                v = l;
            } else if (type == 3) v = new TextView(act);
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
                android.widget.LinearLayout l = (android.widget.LinearLayout) h.itemView;
                String[] parts = o.optString("t").split(" \u00b7 ", 2);
                for (int j = 0; j < 2; j++) {
                    TextView x = (TextView) l.getChildAt(j);
                    x.setText(parts.length > j ? parts[j] : "");
                    x.setTextColor(0xFFF0A500);
                    x.setTextSize(j == 0 ? 17 : 14);
                    x.setTypeface(null, j == 0 ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
                    x.setPadding(px(14), px(14), px(14), px(12));
                }
                l.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
                    js("act('" + o.optString("a") + "')");
                }});
                return;
            }
            if (getItemViewType(i) == 3) {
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
            boolean round = !inRow && !shorts;
            if (round) { w = (screen - px(48)) / 3; hh = w * 3 / 2; }
            f.setTag(round ? "round" : null);
            int gap = round ? 0 : px(1);
            f.setPadding(gap, gap, gap, gap);
            GradientDrawable shape = new GradientDrawable();
            shape.setColor(0xFF222222);
            shape.setCornerRadius(round ? px(6) : 0);
            f.getChildAt(0).setBackground(shape);
            f.getChildAt(0).setClipToOutline(true);
            f.setLayoutParams(new RecyclerView.LayoutParams(inRow ? w : -1, hh));
            Glide.with(act).load(o.optString("img")).format(com.bumptech.glide.load.DecodeFormat.PREFER_RGB_565)
                .override(w, hh).transform(o.optString("img").endsWith("mp-fallback.webp") ? new com.bumptech.glide.load.resource.bitmap.FitCenter() : new com.bumptech.glide.load.resource.bitmap.CenterCrop()).into((ImageView) f.getChildAt(0));
            TextView t = (TextView) f.getChildAt(1);
            t.setText(o.optString("t"));
            t.setVisibility(o.optString("t").length() > 0 ? View.VISIBLE : View.GONE);
            FrameLayout.LayoutParams tl = new FrameLayout.LayoutParams(-2, -2, shorts ? Gravity.BOTTOM | Gravity.START : round ? Gravity.TOP | Gravity.START : Gravity.CENTER);
            if (round) tl.setMargins(px(5), px(5), 0, 0);
            t.setLayoutParams(tl);
            GradientDrawable bg = null;
            if (!shorts) { bg = new GradientDrawable(); bg.setColor(0xB3000000); bg.setCornerRadius(px(4)); }
            t.setBackground(bg);
            f.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
                js("open(" + JSONObject.quote(o.optString("id")) + "," + o.optInt("s") + ")");
            }});
        }
    }
}
