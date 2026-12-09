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

    private static class Item {
        String k = "", id = "", hsig = "";
        float h, gap, ox, cw;
        boolean more;
        JSONArray bx;
        JSONObject rp;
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
                rv.setVisibility(View.VISIBLE);
            } catch (Throwable t) { fail(); }
        } });
    }

    @JavascriptInterface public void hide() {
        act.runOnUiThread(new Runnable() { @Override public void run() { if (rv != null) rv.setVisibility(View.GONE); if (navHid) { navHid = false; js("window._ppNavHome2&&_ppNavHome2(0)"); } } });
    }

    private void ensure() {
        if (rv != null) return;
        fonts();
        rv = new RecyclerView(act);
        flm = new LinearLayoutManager(act);
        rv.setLayoutManager(flm);
        rv.setOverScrollMode(View.OVER_SCROLL_NEVER);
        rv.setItemAnimator(null);
        rv.setItemViewCacheSize(8);
        rv.setHasFixedSize(true);
        try { rv.getRecycledViewPool().setMaxRecycledViews(0, 14); } catch (Throwable t) { }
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
                boolean hideNav;
                if (!r.canScrollVertically(-1)) hideNav = false;
                else if (dy >= 3 * d) hideNav = true;
                else if (dy <= -3 * d) hideNav = false;
                else return;
                if (hideNav != navHid) { navHid = hideNav; js("window._ppNavHome2&&_ppNavHome2(" + (hideNav ? 1 : 0) + ")"); }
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
        boolean append = ia.length() >= oldN;
        for (int i = 0; i < ia.length(); i++) {
            Item n = new Item(ia.getJSONObject(i));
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
            RequestBuilder<android.graphics.drawable.Drawable> rb = Glide.with(act).load(b.getString("im")).override(bw, bh);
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
        @Override public void onViewRecycled(RecyclerView.ViewHolder h) { if (h instanceof RowVH) ((RowVH) h).save(); }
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
