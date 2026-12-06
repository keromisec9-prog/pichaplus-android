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
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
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
import android.widget.ImageView;
import android.widget.TextView;
import androidx.core.graphics.PathParser;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.bumptech.glide.Glide;
import com.bumptech.glide.request.target.CustomTarget;
import com.bumptech.glide.request.transition.Transition;
import java.util.ArrayList;
import org.json.JSONArray;
import org.json.JSONObject;

public class HomeController {
    private final Activity act;
    private final WebView web;
    private RecyclerView rv;
    private Adapter ad;
    private final ArrayList<Item> items = new ArrayList<Item>();
    private final RecyclerView.RecycledViewPool pool = new RecyclerView.RecycledViewPool();
    private final Typeface[] inter = new Typeface[4];
    private Typeface bebas;
    private boolean fontsDone = false;

    private static class Item {
        String k = "", id = "", hsig = "";
        float h, gap;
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
            more = o.optInt("m") == 1;
            bx = o.optJSONArray("bx"); if (bx == null) bx = new JSONArray();
            rp = o.optJSONObject("rp");
            JSONArray ca2 = o.optJSONArray("cards");
            if (ca2 != null) for (int i = 0; i < ca2.length(); i++) { JSONObject c = ca2.getJSONObject(i); cards.add(c); csig.add(c.toString()); }
            hsig = bx.toString() + String.valueOf(rp) + h + "|" + gap;
        }
    }

    public HomeController(Activity a, WebView w) { act = a; web = w; }

    private float dp(double v) { return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, (float) v, act.getResources().getDisplayMetrics()); }
    private int px(double v) { return Math.round(dp(v)); }
    private void js(final String code) {
        web.post(new Runnable() { @Override public void run() { try { web.evaluateJavascript(code, null); } catch (Throwable t) { } } });
    }
    private void fail() { js("window._ppHm&&_ppHm.fail()"); }

    private void fonts() {
        if (fontsDone) return;
        fontsDone = true;
        String[] n = {"inter_300", "inter_400", "inter_500", "inter_600"};
        for (int i = 0; i < 4; i++) {
            try { inter[i] = Typeface.createFromAsset(act.getAssets(), "fonts/" + n[i] + ".ttf"); } catch (Throwable t) { inter[i] = Typeface.DEFAULT; }
        }
        try { bebas = Typeface.createFromAsset(act.getAssets(), "fonts/bebas_neue_400.ttf"); } catch (Throwable t) { bebas = Typeface.DEFAULT_BOLD; }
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
        act.runOnUiThread(new Runnable() { @Override public void run() { if (rv != null) rv.setVisibility(View.GONE); } });
    }

    private void ensure() {
        if (rv != null) return;
        fonts();
        rv = new RecyclerView(act);
        rv.setLayoutManager(new LinearLayoutManager(act));
        rv.setOverScrollMode(View.OVER_SCROLL_NEVER);
        rv.setItemAnimator(null);
        rv.setItemViewCacheSize(2);
        rv.setTag("ppHomeRv");
        ad = new Adapter();
        rv.setAdapter(ad);
        rv.setVisibility(View.GONE);
        ViewGroup par = (ViewGroup) web.getParent();
        par.addView(rv, par.indexOfChild(web) + 1, new FrameLayout.LayoutParams(-1, px(300)));
    }

    private void applyData(JSONObject o) throws Exception {
        ensure();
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
        items.clear(); items.addAll(ni);
        if (structure) ad.notifyDataSetChanged();
        else for (Integer p : changed) ad.notifyItemChanged(p);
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

    private View makeBox(JSONObject b) throws Exception {
        View v;
        if (b.has("hb")) {
            final ImageView iv = new ImageView(act);
            iv.setScaleType(ImageView.ScaleType.MATRIX);
            final int bw = px(b.optDouble("w")), bh = px(b.optDouble("h"));
            Glide.with(act).asBitmap().load(b.getString("hb")).into(new CustomTarget<Bitmap>(bw, bh) {
                @Override public void onResourceReady(Bitmap bmp, Transition<? super Bitmap> t) {
                    iv.setImageBitmap(bmp);
                    float s = Math.max((float) bw / bmp.getWidth(), (float) bh / bmp.getHeight());
                    Matrix m = new Matrix();
                    m.setScale(s, s);
                    m.postTranslate((bw - bmp.getWidth() * s) / 2f, 0f);
                    iv.setImageMatrix(m);
                }
                @Override public void onLoadCleared(Drawable d) { }
            });
            v = iv;
        } else if (b.has("ov")) {
            v = new Ov(act);
        } else if (b.has("sv") || b.has("gl")) {
            PV pv = new PV(act);
            if (b.has("sv")) {
                JSONArray ps = b.getJSONArray("sv");
                for (int i = 0; i < ps.length(); i++) { try { pv.ps.add(PathParser.createPathFromPathData(ps.getString(i))); } catch (Throwable t) { } }
                pv.vb = (float) b.optDouble("vb", 24); pv.fill = b.optInt("f"); pv.stroke = b.optInt("s"); pv.sw = (float) b.optDouble("sw", 0);
            } else {
                String d = glyph(b.optString("gl"));
                if (d == null) return null;
                pv.ps.add(PathParser.createPathFromPathData(d));
                pv.fill = b.optInt("c");
            }
            v = pv;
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
            t.setMaxLines(ml);
            if (ml > 1) {
                Paint.FontMetrics fm = t.getPaint().getFontMetrics();
                t.setLineSpacing(dp(b.optDouble("lh", fs * 1.2)) - (fm.descent - fm.ascent), 1f);
                t.setEllipsize(TextUtils.TruncateAt.END);
            } else {
                t.setHorizontallyScrolling(true);
            }
            if (b.optInt("ul") == 1) t.setPaintFlags(t.getPaintFlags() | Paint.UNDERLINE_TEXT_FLAG);
            JSONArray sh = b.optJSONArray("sh");
            if (sh != null) t.setShadowLayer(dp(sh.getDouble(3)), dp(sh.getDouble(1)), dp(sh.getDouble(2)), sh.getInt(0));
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
                @Override public void onClick(View x) { js("window._ppHm&&_ppHm.act(" + JSONObject.quote(a) + "," + JSONObject.quote(ar) + ")"); }
            });
        }
        return v;
    }

    private void addBoxes(FrameLayout f, JSONArray bx) {
        for (int i = 0; i < bx.length(); i++) {
            try {
                JSONObject b = bx.getJSONObject(i);
                View v = makeBox(b);
                if (v == null) continue;
                int w = px(b.optDouble("w")), h = px(b.optDouble("h"));
                if (b.has("t") && b.optInt("ml", 1) <= 1) w += px(3);
                FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(w, h);
                lp.leftMargin = px(b.optDouble("x")); lp.topMargin = px(b.optDouble("y"));
                f.addView(v, lp);
            } catch (Throwable t) { }
        }
    }

    private class Adapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
        @Override public int getItemViewType(int p) { return items.get(p).k.equals("r") ? 1 : 0; }
        @Override public int getItemCount() { return items.size(); }
        @Override public RecyclerView.ViewHolder onCreateViewHolder(ViewGroup parent, int t) { return t == 1 ? new RowVH() : new PlainVH(); }
        @Override public void onBindViewHolder(RecyclerView.ViewHolder h, int p) {
            Item it = items.get(p);
            RecyclerView.LayoutParams lp = new RecyclerView.LayoutParams(-1, px(it.h));
            lp.topMargin = px(it.gap);
            h.itemView.setLayoutParams(lp);
            if (h instanceof RowVH) ((RowVH) h).bind(it); else ((PlainVH) h).bind(it);
        }
        @Override public void onViewRecycled(RecyclerView.ViewHolder h) { if (h instanceof RowVH) ((RowVH) h).save(); }
    }

    private class PlainVH extends RecyclerView.ViewHolder {
        PlainVH() { super(new FrameLayout(act)); }
        void bind(Item it) { FrameLayout f = (FrameLayout) itemView; f.removeAllViews(); addBoxes(f, it.bx); }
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
        final ImageView img; float rad = 6f; Item cur;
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
                    if (p >= 0 && cur != null) js("window._ppHm&&_ppHm.tap(" + JSONObject.quote(cur.id) + "," + p + ")");
                }
            });
        }
        void bind(Item it, JSONObject c) {
            cur = it;
            FrameLayout f = (FrameLayout) itemView;
            JSONObject rp = it.rp;
            RecyclerView.LayoutParams lp = new RecyclerView.LayoutParams(px(rp.optDouble("cw")), px(rp.optDouble("ch")));
            lp.rightMargin = px(rp.optDouble("g"));
            f.setLayoutParams(lp);
            rad = (float) c.optDouble("br", 6);
            f.setBackgroundColor(0xFF1A1A1A);
            f.invalidateOutline();
            while (f.getChildCount() > 1) f.removeViewAt(1);
            String u = c.optString("i");
            if (u.length() > 0) Glide.with(act).load(u).override(px(rp.optDouble("cw")), px(rp.optDouble("ch"))).centerCrop().into(img);
            else img.setImageDrawable(null);
            double fl = c.optDouble("f", 1);
            if (fl < 1) { int g = (int) Math.round(fl * 255); img.setColorFilter(new LightingColorFilter(0xFF000000 | (g << 16) | (g << 8) | g, 0)); }
            else img.clearColorFilter();
            JSONArray bx = c.optJSONArray("bx");
            if (bx != null) addBoxes(f, bx);
        }
    }
}
