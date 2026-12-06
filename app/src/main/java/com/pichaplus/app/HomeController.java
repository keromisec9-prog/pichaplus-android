package com.pichaplus.app;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.LightingColorFilter;
import android.graphics.Outline;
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
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.bumptech.glide.Glide;
import com.bumptech.glide.load.DecodeFormat;
import java.util.ArrayList;
import org.json.JSONArray;
import org.json.JSONObject;

public class HomeController {
    private final Activity act;
    private final WebView web;
    private RecyclerView rv;
    private Adapter ad;
    private final ArrayList<Row> rows = new ArrayList<Row>();
    private final RecyclerView.RecycledViewPool pool = new RecyclerView.RecycledViewPool();
    private Hero hero = new Hero();
    private String heroSig = "";
    private float cardW = 120f;
    private boolean cwSet = false;
    private int bg = 0xFF0F0F0F;

    private static class Card { String img = "", name = ""; int pct; boolean locked, isNew; }
    private static class Row {
        String id = "", title = ""; boolean see, more;
        ArrayList<Card> cards = new ArrayList<Card>();
        CardAdapter ca; Parcelable state; long lastMore;
    }
    private static class Hero { String img = "", rating = "", title = "", meta = "", desc = ""; }

    public HomeController(Activity a, WebView w) { act = a; web = w; }

    private float dp(float v) { return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, act.getResources().getDisplayMetrics()); }
    private int px(float v) { return Math.round(dp(v)); }
    private void js(final String code) {
        web.post(new Runnable() { @Override public void run() { try { web.evaluateJavascript(code, null); } catch (Throwable t) { } } });
    }
    private void fail() { js("window._ppHm&&_ppHm.fail()"); }

    private TextView tv(float sp, int color, boolean bold) {
        TextView t = new TextView(act);
        t.setTextSize(sp); t.setTextColor(color);
        if (bold) t.setTypeface(null, Typeface.BOLD);
        return t;
    }
    private TextView btn(String s, int fill, int txt) {
        TextView t = tv(15, txt, true);
        t.setText(s); t.setGravity(Gravity.CENTER);
        GradientDrawable g = new GradientDrawable(); g.setColor(fill); g.setCornerRadius(dp(6));
        t.setBackground(g);
        return t;
    }

    @JavascriptInterface public boolean available() { return true; }

    @JavascriptInterface public void data(final String json) {
        act.runOnUiThread(new Runnable() { @Override public void run() { try { applyData(new JSONObject(json)); } catch (Throwable t) { fail(); } } });
    }

    @JavascriptInterface public void show(final float top, final float h, final int color) {
        act.runOnUiThread(new Runnable() { @Override public void run() {
            try {
                bg = color;
                ensure();
                rv.setBackgroundColor(color);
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
        if (!cwSet) {
            float c = (float) o.optDouble("cw", 0);
            if (c >= 60 && c <= 400) cardW = c;
            cwSet = true;
        }
        JSONObject h = o.optJSONObject("hero");
        if (h != null) {
            Hero n = new Hero();
            n.img = h.optString("i"); n.rating = h.optString("r"); n.title = h.optString("t");
            n.meta = h.optString("m"); n.desc = h.optString("d");
            String sig = n.img + "|" + n.rating + "|" + n.title + "|" + n.meta + "|" + n.desc;
            if (!sig.equals(heroSig)) { heroSig = sig; hero = n; ad.notifyItemChanged(0); }
        }
        JSONArray ra = o.getJSONArray("rows");
        ArrayList<Row> nr = new ArrayList<Row>();
        ArrayList<Integer> changed = new ArrayList<Integer>();
        boolean structure = ra.length() != rows.size();
        for (int i = 0; i < ra.length(); i++) {
            JSONObject ro = ra.getJSONObject(i);
            String id = ro.getString("id");
            if (i >= rows.size() || !rows.get(i).id.equals(id)) structure = true;
            Row old = null;
            for (Row x : rows) { if (x.id.equals(id)) { old = x; break; } }
            Row r = old != null ? old : new Row();
            String nt = ro.optString("t");
            if (old != null && !old.title.equals(nt)) changed.add(i + 1);
            r.id = id; r.title = nt; r.see = ro.optInt("s") == 1; r.more = ro.optInt("m") == 1;
            JSONArray ca = ro.getJSONArray("c");
            ArrayList<Card> cards = new ArrayList<Card>();
            for (int k = 0; k < ca.length(); k++) {
                JSONObject co = ca.getJSONObject(k);
                Card c = new Card();
                c.img = co.optString("i"); c.name = co.optString("n"); c.pct = co.optInt("p");
                c.locked = co.optInt("l") == 1; c.isNew = co.optInt("w") == 1;
                cards.add(c);
            }
            if (old == null) {
                r.cards = cards;
            } else {
                int on = r.cards.size(), nn = cards.size();
                boolean prefix = on > 0 && nn >= on;
                boolean same = prefix && nn == on;
                for (int k = 0; prefix && k < on; k++) {
                    Card a = r.cards.get(k), b = cards.get(k);
                    if (!a.img.equals(b.img)) { prefix = false; same = false; }
                    else if (a.pct != b.pct || a.locked != b.locked || a.isNew != b.isNew) same = false;
                }
                r.cards = cards;
                if (same) { }
                else if (prefix && nn > on) { if (r.ca != null) r.ca.notifyItemRangeInserted(on, nn - on); }
                else { r.state = null; if (r.ca != null) r.ca.notifyDataSetChanged(); }
            }
            nr.add(r);
        }
        rows.clear(); rows.addAll(nr);
        if (structure) ad.notifyDataSetChanged();
        else for (Integer p : changed) ad.notifyItemChanged(p);
    }

    private class Adapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
        @Override public int getItemViewType(int p) { return p == 0 ? 0 : 1; }
        @Override public int getItemCount() { return rows.size() + 1; }
        @Override public RecyclerView.ViewHolder onCreateViewHolder(ViewGroup parent, int t) {
            if (t == 0) {
                int w = parent.getWidth() > 0 ? parent.getWidth() : act.getResources().getDisplayMetrics().widthPixels;
                return new HeroVH(w);
            }
            return new RowVH();
        }
        @Override public void onBindViewHolder(RecyclerView.ViewHolder h, int p) {
            if (h instanceof HeroVH) ((HeroVH) h).bind(hero); else ((RowVH) h).bind(rows.get(p - 1));
        }
        @Override public void onViewRecycled(RecyclerView.ViewHolder h) {
            if (h instanceof RowVH) ((RowVH) h).save();
        }
    }

    private class HeroVH extends RecyclerView.ViewHolder {
        final ImageView img; final TextView rating, title, meta, desc; final int w, h;
        HeroVH(int width) {
            super(new FrameLayout(act));
            FrameLayout f = (FrameLayout) itemView;
            w = width; h = Math.min(px(460), Math.round(width * 1.2f));
            f.setLayoutParams(new RecyclerView.LayoutParams(-1, h));
            img = new ImageView(act);
            img.setScaleType(ImageView.ScaleType.CENTER_CROP);
            f.addView(img, new FrameLayout.LayoutParams(-1, -1));
            View shade = new View(act);
            shade.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{bg & 0x00FFFFFF, bg}));
            f.addView(shade, new FrameLayout.LayoutParams(-1, -1));
            LinearLayout box = new LinearLayout(act);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setGravity(Gravity.BOTTOM);
            box.setPadding(px(16), px(16), px(16), px(18));
            f.addView(box, new FrameLayout.LayoutParams(-1, -1));
            rating = tv(13, 0xFFF0B429, true);
            title = tv(26, Color.WHITE, true); title.setMaxLines(2); title.setEllipsize(TextUtils.TruncateAt.END);
            meta = tv(13, 0xFFB0B0B0, false);
            desc = tv(14, 0xFFD0D0D0, false); desc.setMaxLines(3); desc.setEllipsize(TextUtils.TruncateAt.END);
            desc.setPadding(0, px(8), 0, px(12));
            box.addView(rating); box.addView(title); box.addView(meta); box.addView(desc);
            LinearLayout btns = new LinearLayout(act);
            TextView play = btn("Play", Color.WHITE, Color.BLACK);
            TextView info = btn("More Info", 0x66808080, Color.WHITE);
            LinearLayout.LayoutParams l1 = new LinearLayout.LayoutParams(0, px(44), 1f); l1.rightMargin = px(10);
            btns.addView(play, l1);
            btns.addView(info, new LinearLayout.LayoutParams(0, px(44), 1f));
            box.addView(btns, new LinearLayout.LayoutParams(-1, -2));
            play.setOnClickListener(v -> js("window._ppHm&&_ppHm.heroPlay()"));
            info.setOnClickListener(v -> js("window._ppHm&&_ppHm.heroInfo()"));
        }
        void bind(Hero hr) {
            rating.setText(hr.rating); title.setText(hr.title); meta.setText(hr.meta); desc.setText(hr.desc);
            if (hr.img.length() > 0) Glide.with(act).load(hr.img).override(w, h).centerCrop().into(img);
            else img.setImageDrawable(null);
        }
    }

    private class RowVH extends RecyclerView.ViewHolder {
        final TextView title, arrow; final RecyclerView inner; final LinearLayoutManager lm; Row row;
        RowVH() {
            super(new LinearLayout(act));
            LinearLayout l = (LinearLayout) itemView;
            l.setOrientation(LinearLayout.VERTICAL);
            l.setLayoutParams(new RecyclerView.LayoutParams(-1, -2));
            l.setPadding(0, 0, 0, px(6));
            LinearLayout head = new LinearLayout(act);
            head.setOrientation(LinearLayout.HORIZONTAL);
            head.setGravity(Gravity.CENTER_VERTICAL);
            head.setPadding(px(16), px(18), px(8), px(8));
            title = tv(17, Color.WHITE, true); title.setSingleLine(true); title.setEllipsize(TextUtils.TruncateAt.END);
            head.addView(title, new LinearLayout.LayoutParams(0, -2, 1f));
            arrow = tv(22, Color.WHITE, true); arrow.setText("\u2192"); arrow.setPadding(px(12), px(2), px(12), px(2));
            head.addView(arrow, new LinearLayout.LayoutParams(-2, -2));
            l.addView(head, new LinearLayout.LayoutParams(-1, -2));
            inner = new RecyclerView(act);
            lm = new LinearLayoutManager(act, LinearLayoutManager.HORIZONTAL, false);
            lm.setInitialPrefetchItemCount(4);
            inner.setLayoutManager(lm);
            inner.setRecycledViewPool(pool);
            inner.setHasFixedSize(true);
            inner.setItemAnimator(null);
            inner.setOverScrollMode(View.OVER_SCROLL_NEVER);
            inner.setClipToPadding(false);
            inner.setPadding(px(16), 0, px(8), 0);
            l.addView(inner, new LinearLayout.LayoutParams(-1, Math.round(px(cardW) * 1.5f)));
            arrow.setOnClickListener(v -> { if (row != null) js("window._ppHm&&_ppHm.see(" + JSONObject.quote(row.id) + ")"); });
            inner.addOnScrollListener(new RecyclerView.OnScrollListener() {
                @Override public void onScrolled(RecyclerView r, int dx, int dy) {
                    Row rw = row;
                    if (rw == null || !rw.more || dx <= 0) return;
                    if (lm.findLastVisibleItemPosition() >= rw.cards.size() - 4) {
                        long n = System.currentTimeMillis();
                        if (n - rw.lastMore > 1200) { rw.lastMore = n; js("window._ppHm&&_ppHm.more(" + JSONObject.quote(rw.id) + ")"); }
                    }
                }
            });
        }
        void save() { if (row != null) row.state = lm.onSaveInstanceState(); }
        void bind(Row r) {
            save();
            row = r;
            title.setText(r.title);
            arrow.setVisibility(r.see ? View.VISIBLE : View.INVISIBLE);
            CardAdapter ca = new CardAdapter(r);
            r.ca = ca;
            inner.setAdapter(ca);
            if (r.state != null) lm.onRestoreInstanceState(r.state);
        }
    }

    private class CardAdapter extends RecyclerView.Adapter<CardVH> {
        final Row row;
        CardAdapter(Row r) { row = r; }
        @Override public int getItemCount() { return row.cards.size(); }
        @Override public CardVH onCreateViewHolder(ViewGroup p, int t) { return new CardVH(); }
        @Override public void onBindViewHolder(CardVH h, int i) { h.bind(row.cards.get(i), row); }
    }

    private class CardVH extends RecyclerView.ViewHolder {
        final ImageView img; final FrameLayout prog; final View bar; final TextView badge; final int w, h; Row cur;
        CardVH() {
            super(new FrameLayout(act));
            FrameLayout f = (FrameLayout) itemView;
            w = px(cardW); h = Math.round(w * 1.5f);
            RecyclerView.LayoutParams lp = new RecyclerView.LayoutParams(w, h);
            lp.rightMargin = px(8);
            f.setLayoutParams(lp);
            GradientDrawable ph = new GradientDrawable(); ph.setColor(0xFF1A1A1A); ph.setCornerRadius(dp(6));
            f.setBackground(ph);
            f.setClipToOutline(true);
            f.setOutlineProvider(new ViewOutlineProvider() {
                @Override public void getOutline(View v, Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), dp(6)); }
            });
            img = new ImageView(act);
            img.setScaleType(ImageView.ScaleType.CENTER_CROP);
            f.addView(img, new FrameLayout.LayoutParams(-1, -1));
            badge = tv(10, Color.WHITE, true); badge.setText("NEW");
            GradientDrawable bgd = new GradientDrawable(); bgd.setColor(0xFFE50914); bgd.setCornerRadius(dp(3));
            badge.setBackground(bgd); badge.setPadding(px(5), px(2), px(5), px(2));
            FrameLayout.LayoutParams bp = new FrameLayout.LayoutParams(-2, -2);
            bp.leftMargin = px(6); bp.topMargin = px(6);
            f.addView(badge, bp);
            prog = new FrameLayout(act);
            prog.setBackgroundColor(0x55FFFFFF);
            bar = new View(act);
            bar.setBackgroundColor(0xFFF0B429);
            prog.addView(bar, new FrameLayout.LayoutParams(0, -1));
            FrameLayout.LayoutParams pp = new FrameLayout.LayoutParams(-1, px(3));
            pp.gravity = Gravity.BOTTOM;
            f.addView(prog, pp);
            f.setOnClickListener(v -> {
                int p = getAdapterPosition();
                if (p >= 0 && cur != null) js("window._ppHm&&_ppHm.tap(" + JSONObject.quote(cur.id) + "," + p + ")");
            });
        }
        void bind(Card c, Row r) {
            cur = r;
            if (c.img.length() > 0) Glide.with(act).load(c.img).format(DecodeFormat.PREFER_RGB_565).override(w, h).centerCrop().into(img);
            else img.setImageDrawable(null);
            img.setColorFilter(c.locked ? new LightingColorFilter(0xFF666666, 0) : null);
            badge.setVisibility(c.isNew ? View.VISIBLE : View.GONE);
            prog.setVisibility(c.pct > 0 ? View.VISIBLE : View.GONE);
            FrameLayout.LayoutParams bl = (FrameLayout.LayoutParams) bar.getLayoutParams();
            bl.width = Math.round(w * Math.min(100, c.pct) / 100f);
            bar.setLayoutParams(bl);
        }
    }
}
