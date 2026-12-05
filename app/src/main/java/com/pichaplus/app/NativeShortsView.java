package com.pichaplus.app;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.SystemClock;
import android.os.Looper;
import android.text.TextUtils;
import android.util.SparseArray;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.TextureView;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import androidx.core.graphics.PathParser;
import androidx.media3.common.C;
import androidx.media3.common.MediaItem;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.common.Timeline;
import androidx.media3.common.VideoSize;
import androidx.media3.exoplayer.DefaultLoadControl;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.recyclerview.widget.RecyclerView;
import androidx.viewpager2.widget.ViewPager2;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class NativeShortsView extends FrameLayout {
    public interface Host { void js(String code); }

    private static final int GOLD = 0xFFE5B93C;
    private static final int RED = 0xFFFF3B5C;
    private static final String P_GIFT = "M20 6h-2.18c.11-.31.18-.65.18-1 0-1.66-1.34-3-3-3-1.05 0-1.96.54-2.5 1.35l-.5.67-.5-.68C10.96 2.54 10.05 2 9 2 7.34 2 6 3.34 6 5c0 .35.07.69.18 1H4c-1.11 0-1.99.89-1.99 2L2 19c0 1.11.89 2 2 2h16c1.11 0 2-.89 2-2V8c0-1.11-.89-2-2-2zm-5-2c.55 0 1 .45 1 1s-.45 1-1 1-1-.45-1-1 .45-1 1-1zM9 4c.55 0 1 .45 1 1s-.45 1-1 1-1-.45-1-1 .45-1 1-1zm11 15H4v-2h16v2zm0-5H4V8h5.08L7 10.83 8.62 12 11 8.76l1-1.36 1 1.36L15.38 12 17 10.83 14.92 8 20 8v6z";
    private static final String P_HEART = "M12 21.35 l-1.45-1.32 C5.4 15.36 2 12.28 2 8.5 C2 5.42 4.42 3 7.5 3 c1.74 0 3.41 0.81 4.5 2.09 C13.09 3.81 14.76 3 16.5 3 C19.58 3 22 5.42 22 8.5 c0 3.78-3.4 6.86-8.55 11.54 L12 21.35 z";
    private static final String P_SHARE = "M18 16.08 c-0.76 0-1.44 0.3-1.96 0.77 L8.91 12.7 c0.05-0.23 0.09-0.46 0.09-0.7 s-0.04-0.47-0.09-0.7 l7.05-4.11 c0.54 0.5 1.25 0.81 2.04 0.81 1.66 0 3-1.34 3-3 s-1.34-3-3-3-3 1.34-3 3 c0 0.24 0.04 0.47 0.09 0.7 L8.04 9.81 C7.5 9.31 6.79 9 6 9 c-1.66 0-3 1.34-3 3 s1.34 3 3 3 c0.79 0 1.5-0.31 2.04-0.81 l7.12 4.16 c-0.05 0.21-0.08 0.43-0.08 0.65 0 1.61 1.31 2.92 2.92 2.92 1.61 0 2.92-1.31 2.92-2.92 s-1.31-2.92-2.92-2.92 z";
    private static final String P_SAVE = "M17 3H7c-1.1 0-1.99 0.9-1.99 2L5 21l7-3 7 3V5c0-1.1-0.9-2-2-2z";
    private static final String P_BACK = "M20 11H7.83l5.59-5.59L12 4l-8 8 8 8 1.41-1.41L7.83 13H20v-2z";
    private static final String P_PLAY = "M8 5v14l11-7z";
    private static final String P_COMMENT = "M7 3H17A5 5 0 0 1 22 8V12A5 5 0 0 1 17 17H11L7 21V17A5 5 0 0 1 2 12V8A5 5 0 0 1 7 3ZM7.2 10a1.3 1.3 0 1 0 2.6 0a1.3 1.3 0 1 0-2.6 0ZM10.7 10a1.3 1.3 0 1 0 2.6 0a1.3 1.3 0 1 0-2.6 0ZM14.2 10a1.3 1.3 0 1 0 2.6 0a1.3 1.3 0 1 0-2.6 0Z";
    private static final android.util.LruCache<String, android.graphics.Bitmap> AV_CACHE = new android.util.LruCache<>(24);
    private static final String P_AUTO_ON = "M12 3.5L4 11.5H8V15.5H16V11.5H20L12 3.5Z M9 17.5H15V19.5H9V17.5Z M10 21H14V22.5H10V21Z";
    private static final String P_AUTO_OFF = "M12 3.5L7 8.5H10V14H14V8.5H17L12 3.5Z M8.5 16H15.5V18H8.5V16Z M4.2 5L18.8 19.6L20.2 18.2L5.6 3.6L4.2 5Z";
    private static final String P_FULL_IN = "M7 14H5v5h5v-2H7v-3z M5 10h2V7h3V5H5v5z M17 17h-3v2h5v-5h-2v3z M14 5v2h3v3h2V5h-5z";
    private static final String P_FULL_OUT = "M5 16h3v3h2v-5H5v2z M8 8H5v2h5V5H8v3z M14 19h2v-3h3v-2h-5v5z M16 8V5h-2v5h5V8h-3z";

    static final class Item {
        String id = "", meta = "", title = "", desc = "", cta = "", likeCount = "Like", saveLabel = "Save", saveCount = "", commentCount = "", user = "", avatar = "";
        boolean isShort, liked, saved, studio, plus;
        long preStartMs;
        String url;
    }

    private final Host host;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final List<Item> items = new ArrayList<>();
    private final Map<String, String> urlById = new HashMap<>();
    private final SparseArray<SP> players = new SparseArray<>();
    private final SparseArray<Slide> slides = new SparseArray<>();
    private ViewPager2 pager;
    private TextView dbgTv;
    private final ArrayList<String> dbgLines = new ArrayList<>();
    private long tOpen;
    void dbg(String s) {
        dbgLines.add(s);
        while (dbgLines.size() > 9) dbgLines.remove(0);
        if (dbgTv != null) dbgTv.setText(TextUtils.join("\n", dbgLines));
    }
    private int cur = 0;
    private android.graphics.Rect clipR = null;
    private long clipMs = 30000L;
    private boolean auto = true, full = false, overlay = false, shown = false, hostPaused = false;

    static int dp(Context c, float v) { return Math.round(v * c.getResources().getDisplayMetrics().density); }
    private void act(String a, int i) { host.js("window._mpfNatAct&&window._mpfNatAct('" + a + "'," + i + ")"); }

    void commentsShow(android.content.Context c, String key, String token, String api, String emo) {
        try { new CommentsSheet(c, host).show(key, token, api, new org.json.JSONArray(emo)); } catch (Throwable t) { }
    }

    public NativeShortsView(Context c, Host host) {
        super(c);
        this.host = host;
        setBackgroundColor(Color.BLACK);
        setVisibility(GONE);
        pager = new ViewPager2(c);
        pager.setOrientation(ViewPager2.ORIENTATION_VERTICAL);
        pager.setOffscreenPageLimit(1);
        pager.setAdapter(new Adapter());
        View rv = pager.getChildAt(0);
        if (rv instanceof RecyclerView) rv.setOverScrollMode(View.OVER_SCROLL_NEVER);
        pager.registerOnPageChangeCallback(new ViewPager2.OnPageChangeCallback() {
            @Override public void onPageSelected(int pos) { activate(pos); }
        });
        addView(pager, new LayoutParams(-1, -1));
        buildGift(c);
        dbgTv = new TextView(c);
        dbgTv.setTextColor(0xFF00FF88);
        dbgTv.setTextSize(10);
        dbgTv.setBackgroundColor(0x99000000);
        dbgTv.setPadding(dp(c, 6), dp(c, 3), dp(c, 6), dp(c, 3));
        LayoutParams dl = new LayoutParams(-2, -2, Gravity.TOP | Gravity.END);
        dl.topMargin = dp(c, 70);
        dl.rightMargin = dp(c, 8);
        ;
    }

    // ---------------- gift sheet (native, drawn over the live video) ----------------
    private static final String[][] GIFTS = {
        {"g1", "Cheer", "10", "\uD83C\uDF89"}, {"g2", "Clap", "20", "\uD83D\uDC4F"}, {"g3", "Popcorn", "25", "\uD83C\uDF7F"}, {"g4", "Star", "50", "\u2B50"},
        {"g5", "Crown", "100", "\uD83D\uDC51"}, {"g6", "Trophy", "250", "\uD83C\uDFC6"}, {"g7", "Rocket", "500", "\uD83D\uDE80"}, {"g8", "Diamond", "1000", "\uD83D\uDC8E"}};
    private FrameLayout giftOv;
    private TextView giftBal, giftErr, giftSend;
    private final View[] giftCells = new View[8];
    private int giftSel = 4, giftIdx = -1;
    private long giftCoins = -1;
    private boolean giftBusy;
    volatile boolean giftOpen;
    private final Runnable giftTimeout = new Runnable() { @Override public void run() { giftBusy = false; if (giftErr != null) giftErr.setText("Taking too long, try again"); giftPaint(); } };

    private TextView giftTv(Context c, String t, float sp, int color, boolean bold) {
        TextView v = new TextView(c);
        v.setText(t); v.setTextSize(sp); v.setTextColor(color);
        if (bold) v.setTypeface(Typeface.DEFAULT_BOLD);
        return v;
    }

    private void buildGift(final Context c) {
        giftOv = new FrameLayout(c);
        giftOv.setBackgroundColor(0x99000000);
        giftOv.setVisibility(GONE);
        giftOv.setClickable(true);
        giftOv.setOnClickListener(new OnClickListener() { @Override public void onClick(View v) { giftClose(true); } });
        LinearLayout sheet = new LinearLayout(c);
        sheet.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF111111);
        float r = dp(c, 18);
        bg.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        sheet.setBackground(bg);
        sheet.setPadding(dp(c, 14), dp(c, 14), dp(c, 14), dp(c, 18));
        sheet.setClickable(true);
        LinearLayout head = new LinearLayout(c);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(giftTv(c, "Send a gift", 16, Color.WHITE, true), new LinearLayout.LayoutParams(0, -2, 1f));
        giftBal = giftTv(c, "\u2014", 14, GOLD, true);
        head.addView(giftBal, new LinearLayout.LayoutParams(-2, -2));
        TextView x = giftTv(c, "\u00D7", 26, 0xFFAAAAAA, false);
        x.setPadding(dp(c, 14), 0, dp(c, 4), 0);
        x.setOnClickListener(new OnClickListener() { @Override public void onClick(View v) { giftClose(true); } });
        head.addView(x, new LinearLayout.LayoutParams(-2, -2));
        sheet.addView(head, new LinearLayout.LayoutParams(-1, -2));
        for (int row = 0; row < 2; row++) {
            LinearLayout line = new LinearLayout(c);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.topMargin = dp(c, 10);
            for (int k = 0; k < 4; k++) {
                final int gi = row * 4 + k;
                LinearLayout cell = new LinearLayout(c);
                cell.setOrientation(LinearLayout.VERTICAL);
                cell.setGravity(Gravity.CENTER_HORIZONTAL);
                cell.setPadding(0, dp(c, 8), 0, dp(c, 8));
                final int rid = c.getResources().getIdentifier("gift_" + GIFTS[gi][1].toLowerCase(java.util.Locale.US), "drawable", c.getPackageName());
                View em;
                if (rid != 0) {
                    android.widget.ImageView gv = new android.widget.ImageView(c);
                    gv.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
                    gv.setImageResource(rid);
                    em = gv;
                } else {
                    TextView te = giftTv(c, GIFTS[gi][3], 26, Color.WHITE, false);
                    te.setGravity(Gravity.CENTER);
                    em = te;
                }
                TextView nm = giftTv(c, GIFTS[gi][1], 11, Color.WHITE, false);
                TextView pr = giftTv(c, GIFTS[gi][2], 11, GOLD, false);
                cell.addView(em, rid != 0 ? new LinearLayout.LayoutParams(dp(c, 40), dp(c, 40)) : new LinearLayout.LayoutParams(-2, -2));
                cell.addView(nm, new LinearLayout.LayoutParams(-2, -2));
                cell.addView(pr, new LinearLayout.LayoutParams(-2, -2));
                cell.setOnClickListener(new OnClickListener() { @Override public void onClick(View v) { giftSel = gi; giftErr.setText(""); giftPaint(); } });
                LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0, -2, 1f);
                cp.leftMargin = dp(c, 3); cp.rightMargin = dp(c, 3);
                line.addView(cell, cp);
                giftCells[gi] = cell;
            }
            sheet.addView(line, lp);
        }
        giftErr = giftTv(c, "", 12, 0xFFFF6B6B, false);
        LinearLayout.LayoutParams ep = new LinearLayout.LayoutParams(-1, -2);
        ep.topMargin = dp(c, 8); ep.bottomMargin = dp(c, 6);
        giftErr.setMinHeight(dp(c, 16));
        sheet.addView(giftErr, ep);
        giftSend = giftTv(c, "Send", 15, 0xFF000000, true);
        giftSend.setGravity(Gravity.CENTER);
        GradientDrawable sb = new GradientDrawable();
        sb.setColor(GOLD); sb.setCornerRadius(dp(c, 10));
        giftSend.setBackground(sb);
        giftSend.setPadding(0, dp(c, 13), 0, dp(c, 13));
        giftSend.setOnClickListener(new OnClickListener() { @Override public void onClick(View v) { giftTapSend(); } });
        sheet.addView(giftSend, new LinearLayout.LayoutParams(-1, -2));
        giftOv.addView(sheet, new LayoutParams(-1, -2, Gravity.BOTTOM));
        addView(giftOv, new LayoutParams(-1, -1));
        giftPaint();
    }

    private void giftPaint() {
        if (giftOv == null) return;
        Context c = getContext();
        for (int k = 0; k < 8; k++) {
            GradientDrawable g = new GradientDrawable();
            g.setCornerRadius(dp(c, 12));
            g.setColor(k == giftSel ? 0xFF2A2412 : 0xFF1A1A1A);
            g.setStroke(dp(c, k == giftSel ? 2 : 1), k == giftSel ? GOLD : 0xFF333333);
            giftCells[k].setBackground(g);
        }
        giftBal.setText(giftCoins < 0 ? "\u2014" : java.text.NumberFormat.getInstance(java.util.Locale.US).format(giftCoins));
        if (!giftBusy) {
            long price = Long.parseLong(GIFTS[giftSel][2]);
            giftSend.setText(giftCoins >= 0 && giftCoins < price ? "Get coins" : "Send " + GIFTS[giftSel][1] + " \u00B7 " + GIFTS[giftSel][2]);
        }
    }

    void giftShow(int idx) {
        if (giftOv == null) return;
        giftIdx = idx; giftBusy = false; giftErr.setText("");
        giftOv.setVisibility(VISIBLE);
        giftOv.bringToFront();
        giftOpen = true;
        giftPaint();
        host.js("window._mpfNatGiftOpen&&window._mpfNatGiftOpen(" + idx + ")");
    }

    void giftClose(boolean tell) {
        if (giftOv == null) return;
        main.removeCallbacks(giftTimeout);
        giftOv.setVisibility(GONE);
        giftOpen = false; giftBusy = false;
        if (tell) host.js("window.__natGiftHs=null");
    }

    private void giftTapSend() {
        if (giftBusy) return;
        long price = Long.parseLong(GIFTS[giftSel][2]);
        if (giftCoins >= 0 && giftCoins < price) {
            giftClose(true);
            host.js("window._mpfNatGiftBuy&&window._mpfNatGiftBuy()");
            return;
        }
        giftBusy = true;
        giftErr.setText("");
        giftSend.setText("Sending\u2026");
        main.removeCallbacks(giftTimeout);
        main.postDelayed(giftTimeout, 20000);
        host.js("window._mpfNatGiftSend&&window._mpfNatGiftSend(" + giftIdx + ",'" + GIFTS[giftSel][0] + "')");
    }

    void giftState(JSONObject o) {
        if (o.has("bal")) giftCoins = o.optLong("bal", -1);
        String m = o.optString("msg", "");
        if (m.length() > 0 && giftErr != null) giftErr.setText(m);
        giftPaint();
    }

    void giftResult(JSONObject o) {
        main.removeCallbacks(giftTimeout);
        giftBusy = false;
        if (o.has("bal")) giftCoins = o.optLong("bal", giftCoins);
        String m = o.optString("msg", "");
        if (o.optBoolean("ok")) {
            giftClose(true);
            try { android.widget.Toast.makeText(getContext(), m, android.widget.Toast.LENGTH_SHORT).show(); } catch (Throwable t) { }
            return;
        }
        giftErr.setText(m);
        giftPaint();
    }

    // ---------------- public API (UI thread) ----------------
    void open(JSONObject cfg) {
        releaseAll();
        overlay = cfg.optBoolean("overlay");
        auto = cfg.optBoolean("auto", true);
        full = false;
        clipMs = Math.max(5, cfg.optInt("clip", 30)) * 1000L;
        tOpen = SystemClock.elapsedRealtime();
        dbgLines.clear();
        NetFactory.get(getContext().getApplicationContext());
        dbg("net: " + NetFactory.kind);
        setItems(cfg.optJSONArray("items"));
        int st0 = Math.max(0, Math.min(cfg.optInt("start", 0), items.size() - 1));
        cur = st0;
        pager.setCurrentItem(st0, false);
        applyFlagsAll();
        main.removeCallbacks(tick);
        main.postDelayed(tick, 200);
        activate(st0);
    }

    void setItems(JSONArray a) {
        try { StringBuilder sb = new StringBuilder(); for (int q = 0; a != null && q < Math.min(4, a.length()); q++) sb.append(a.optJSONObject(q).optString("id")).append(","); ShortsLog.d(-1, "setItems n=" + (a == null ? 0 : a.length()) + " first=" + sb); } catch (Throwable t) { }
        final java.util.ArrayList<String> prevIds = new java.util.ArrayList<>();
        for (Item it0 : items) prevIds.add(it0.id);
        Map<String, Item> old = new HashMap<>();
        for (Item it : items) old.put(it.id, it);
        items.clear();
        if (a != null) {
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.optJSONObject(i);
                if (o == null) continue;
                String id = o.optString("id");
                Item it = old.get(id);
                if (it == null) {
                    it = new Item();
                    it.id = id;
                    it.title = o.optString("t");
                    it.meta = o.optString("m");
                    it.desc = o.optString("d");
                    it.url = urlById.get(id);
                }
                it.isShort = o.optInt("s") == 1;
                it.studio = o.optInt("cr") == 1;
                it.preStartMs = o.optLong("st") * 1000L;
                items.add(it);
            }
        }
        int psz = prevIds.size(), nsz = items.size();
        boolean pre = nsz >= psz;
        for (int q = 0; pre && q < psz; q++) if (!items.get(q).id.equals(prevIds.get(q))) pre = false;
        boolean headOk = psz > 0 && cur >= 0 && cur < Math.min(psz, nsz);
        for (int q = 0; headOk && q <= cur; q++) if (!items.get(q).id.equals(prevIds.get(q))) headOk = false;
        if (psz == 0) pager.getAdapter().notifyDataSetChanged();
        else if (pre) {
            pager.getAdapter().notifyItemRangeChanged(0, psz, Boolean.TRUE);
            if (nsz > psz) pager.getAdapter().notifyItemRangeInserted(psz, nsz - psz);
        } else if (headOk) {
            pager.getAdapter().notifyItemRangeChanged(0, cur + 1, Boolean.TRUE);
            int tp = psz - cur - 1, tn = nsz - cur - 1, common = Math.min(tp, tn);
            if (common > 0) pager.getAdapter().notifyItemRangeChanged(cur + 1, common);
            if (tn > tp) pager.getAdapter().notifyItemRangeInserted(cur + 1 + tp, tn - tp);
            else if (tp > tn) pager.getAdapter().notifyItemRangeRemoved(cur + 1 + tn, tp - tn);
        } else pager.getAdapter().notifyDataSetChanged();
        trimAndEnsure();
    }

    void setUrl(int idx, String id, String url) {
        int ii = -1; for (int q = 0; q < items.size(); q++) if (items.get(q).id.equals(id)) { ii = q; break; }
        ShortsLog.d(-1, "setUrl jsIdx=" + idx + " listIdx=" + ii + " id=" + id);
        urlById.put(id, url);
        dbg("url #" + idx + " +" + (SystemClock.elapsedRealtime() - tOpen) + "ms");
        for (Item it : items) if (it.id.equals(id)) it.url = url;
        ShortsLog.d(-1, "url arrived for " + id + " -> " + "trimAndEnsure()");
        main.post(new Runnable() { @Override public void run() { trimAndEnsure(); } });
        trimAndEnsure();
        updateSpinner(cur);
    }

    void snap(JSONArray a) {
        for (int k = 0; k < a.length(); k++) {
            JSONObject o = a.optJSONObject(k);
            if (o == null) continue;
            int i = o.optInt("i", -1);
            if (i < 0 || i >= items.size()) continue;
            Item it = items.get(i);
            it.meta = o.optString("m");
            it.title = o.optString("t", it.title);
            it.desc = o.optString("d");
            it.cta = o.optString("c");
            it.liked = o.optInt("l") == 1;
            it.likeCount = o.optString("lc", "Like");
            it.saved = o.optInt("s") == 1;
            it.saveLabel = o.optString("sl", "Save");
            it.saveCount = o.optString("sc");
            it.commentCount = o.optString("cc");
            it.plus = o.optInt("pl") == 1;
            it.user = o.optString("u");
            it.avatar = o.optString("av");
            pager.getAdapter().notifyItemChanged(i, "ui");
        }
    }

    void applyState(JSONObject s) {
        boolean v = s.optInt("v") == 1;
        if (v) {
            float d = getResources().getDisplayMetrics().density;
            int x = Math.round(s.optInt("x") * d), y = Math.round(s.optInt("y") * d);
            int w = Math.round(s.optInt("w") * d), hh = Math.round(s.optInt("h") * d);
            ViewGroup.LayoutParams cp = getLayoutParams();
            boolean same = false;
            if (cp instanceof FrameLayout.LayoutParams) {
                FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) cp;
                same = lp.width == w && lp.height == hh && lp.leftMargin == x && lp.topMargin == y;
            }
            if (!same) {
                FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(w, hh);
                lp.leftMargin = x;
                lp.topMargin = y;
                setLayoutParams(lp);
            }
        }
        if (s.has("cw")) {
            float dd = getResources().getDisplayMetrics().density;
            int cx0 = Math.round(s.optInt("cx") * dd), cy0 = Math.round(s.optInt("cy") * dd);
            clipR = new android.graphics.Rect(cx0, cy0, cx0 + Math.round(s.optInt("cw") * dd), cy0 + Math.round(s.optInt("ch") * dd));
        } else clipR = null;
        setClipBounds(clipR);
        modal = s.optInt("m") == 1;
        overlay = s.optInt("o") == 1;
        full = s.optInt("f") == 1;
        auto = s.optInt("a") == 1;
        applyFlagsAll();
        setShown(v);
    }

    private boolean modal;
    boolean isOverlayShown() { return shown && overlay && getVisibility() == VISIBLE; }

    @Override public boolean dispatchTouchEvent(MotionEvent ev) {
        if (modal && ev.getActionMasked() == MotionEvent.ACTION_DOWN) return false;
        if (clipR != null && ev.getActionMasked() == MotionEvent.ACTION_DOWN && !clipR.contains(Math.round(ev.getX()), Math.round(ev.getY()))) return false;
        if (ppSwHandle(ev)) return true;
        return super.dispatchTouchEvent(ev);
    }

    // ---------------- swipe right on the video: back to the Feed tab ----------------
    private int ppSwMode = 2; // 0 = waiting to see where the finger goes, 1 = dragging, 2 = not ours, 3 = settling
    private float ppSwX, ppSwY, ppSwLx, ppSwDx, ppSwV;
    private long ppSwLt;
    private int ppSwSkin = 0xFF0A0A0A;
    private View ppSwSkel;
    private ViewGroup ppSwHost;
    private int ppSwDir = 1;

    void setSkin(int argb) { ppSwSkin = argb; }

    static final class PpSwSkel extends View {
        private final android.graphics.Paint bg = new android.graphics.Paint();
        private final android.graphics.Paint bar = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.RectF rf = new android.graphics.RectF();
        PpSwSkel(Context c, int bgColor) {
            super(c);
            bg.setColor(bgColor);
            bar.setColor(0x33808080);
        }
        private void rr(android.graphics.Canvas cv, float l, float t, float r, float b, float rad) {
            rf.set(l, t, r, b);
            cv.drawRoundRect(rf, rad, rad, bar);
        }
        @Override protected void onDraw(android.graphics.Canvas cv) {
            float w = getWidth(), h = getHeight(), d = getResources().getDisplayMetrics().density;
            cv.drawRect(0, 0, w, h, bg);
            float x = 12 * d, y = 10 * d;
            float[] cw = {54, 86, 72, 90};
            for (float k : cw) { rr(cv, x, y, x + k * d, y + 34 * d, 10 * d); x += (k + 8) * d; }
            y = 54 * d;
            float imgW = w - 24 * d, imgH = imgW * 9f / 16f;
            while (y < h) {
                rr(cv, 12 * d, y, 12 * d + imgW, y + imgH, 12 * d);
                float y2 = y + imgH + 10 * d;
                cv.drawCircle(31 * d, y2 + 19 * d, 19 * d, bar);
                float tx = 62 * d, avail = w - tx - 12 * d;
                rr(cv, tx, y2, tx + avail * 0.75f, y2 + 15 * d, 6 * d);
                rr(cv, tx, y2 + 23 * d, tx + avail * 0.45f, y2 + 35 * d, 6 * d);
                y = y2 + 38 * d + 18 * d;
            }
        }
    }

    // ===== Swipe LEFT on a short -> creator profile (TikTok-style), added Dec 2026 =====
    // Flow: ppSwHandle (touch) -> ppSwBegin shows the PpSwProf skeleton -> on release ppSwAnimate -> ppSwOpenProfile.
    // ppSwOpenProfile asks the page to open the profile (creator: _mpfNatAct('profile'), platform: _ppPlatProfile()).
    // The pager stays parked off-screen (translationX) while the page hides it; setShown(true) resets translationX.
    // The page reports the profile has rendered (PichaShorts.profReady -> ppSwProfReady) and the skeleton fades out.
    // ppSwProfDone is the 6.5s failsafe: it drops the skeleton and, if the profile never opened, slides the pager back.
    // Gotcha: never reset translationX before the page hides the pager (that caused a visible blink in v306).
    // ppSwProfKind(): 1 = creator-owned short, 2 = platform-owned (no creator; the page shows the dummy invite-only
    //                 profile), 0 = no swipe (creator-uploaded but its creator is not loaded yet, or no item).
    private int ppSwProfKind() {
        try {
            if (cur < 0 || cur >= items.size()) return 0;
            Item it = items.get(cur);
            if (it.user != null && !it.user.isEmpty()) return 1;
            return it.studio ? 0 : 2;
        } catch (Throwable t) { return 0; }
    }

    private boolean ppSwCanProfile() { return ppSwProfKind() != 0; }

    private final Runnable ppSwProfDone = new Runnable() {
        @Override public void run() {
            ppSwDropSkel();
            ppSwMode = 2;
            if (shown && getVisibility() == VISIBLE && getTranslationX() != 0f) animate().translationX(0f).setDuration(190).start();
        }
    };

        // Called from the page (ShortsController.profReady) once the profile has rendered: fades the skeleton out.
    // Only acts for the left swipe (ppSwDir < 0).
    void ppSwProfReady() {
        main.removeCallbacks(ppSwProfDone);
        if (ppSwSkel == null || ppSwDir >= 0) return;
        main.postDelayed(new Runnable() {
            @Override public void run() {
                View sk = ppSwSkel;
                if (sk == null) return;
                sk.animate().alpha(0f).setDuration(140).withEndAction(ppSwProfDone).start();
            }
        }, 80);
    }

    private void ppSwOpenProfile() {
        if (ppSwProfKind() == 2) host.js("window._ppPlatProfile&&window._ppPlatProfile()");
        else host.js("window._mpfNatAct&&window._mpfNatAct('profile'," + cur + ")");
        main.postDelayed(ppSwProfDone, 6500);
    }

    // Full-screen skeleton of the creator profile page (cover, back button, avatar, name, stats, tabs, grid).
    // It covers the WHOLE parent (header and bottom nav too) because #ppCr is a full-screen overlay; a pager-sized
    // skeleton made the header and nav pop in when it was removed (the flicker fixed in v308). Keep it matching #ppCr.
    static final class PpSwProf extends View {
        private final android.graphics.Paint bg = new android.graphics.Paint();
        private final android.graphics.Paint bar = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.Paint cov = new android.graphics.Paint();
        private final android.graphics.Paint ln = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.RectF rf = new android.graphics.RectF();
        PpSwProf(Context c) {
            super(c);
            bg.setColor(0xFF0F0F0F);
            ln.setStrokeCap(android.graphics.Paint.Cap.ROUND);
        }
        private void rr(android.graphics.Canvas cv, float l, float t, float r, float b, float rad) {
            rf.set(l, t, r, b);
            cv.drawRoundRect(rf, rad, rad, bar);
        }
        @Override protected void onDraw(android.graphics.Canvas cv) {
            float w = getWidth(), h = getHeight(), d = getResources().getDisplayMetrics().density;
            cv.drawRect(0, 0, w, h, bg);
            float covH = Math.min(300 * d, w / 1.8f);
            cov.setShader(new android.graphics.LinearGradient(0, 0, 0, covH, 0xFF1A1A1A, 0xFF0F0F0F, android.graphics.Shader.TileMode.CLAMP));
            cv.drawRect(0, 0, w, covH, cov);
            float bx = 33 * d, by = 33 * d;
            ln.setStyle(android.graphics.Paint.Style.FILL);
            ln.setColor(0x73000000);
            cv.drawCircle(bx, by, 21 * d, ln);
            ln.setStyle(android.graphics.Paint.Style.STROKE);
            ln.setStrokeWidth(1.5f * d);
            ln.setColor(0x47FFFFFF);
            cv.drawCircle(bx, by, 20.25f * d, ln);
            ln.setStrokeWidth(2.2f * d);
            ln.setColor(0xFFFFFFFF);
            cv.drawLine(bx - 8 * d, by, bx + 8 * d, by, ln);
            cv.drawLine(bx - 8 * d, by, bx - 1 * d, by - 7 * d, ln);
            cv.drawLine(bx - 8 * d, by, bx - 1 * d, by + 7 * d, ln);
            bar.setColor(0xFF262626);
            cv.drawCircle(64 * d, 200 * d, 48 * d, bar);
            bar.setColor(0xFF1E1E1E);
            rr(cv, 126 * d, 196 * d, 276 * d, 216 * d, 6 * d);
            rr(cv, 126 * d, 222 * d, 236 * d, 238 * d, 5 * d);
            float[] sx = {70, 180, 290};
            for (float s : sx) rr(cv, (s - 30) * d, 262 * d, (s + 30) * d, 298 * d, 6 * d);
            float[][] tb = {{16, 60}, {82, 190}, {212, 252}, {282, 344}};
            for (float[] t : tb) rr(cv, t[0] * d, 324 * d, t[1] * d, 344 * d, 6 * d);
            float g = 2 * d, cw = (w - 2 * g) / 3f, ch = 158 * d, y = 368 * d;
            while (y < h) {
                for (int i = 0; i < 3; i++) rr(cv, i * (cw + g), y, i * (cw + g) + cw, y + ch, 0f);
                y += ch + g;
            }
        }
    }

    private final Runnable ppSwFailsafe = new Runnable() {
        @Override public void run() {
            if (getParent() == null) return;
            final float W = getWidth();
            final View sk = ppSwSkel;
            if (sk != null) sk.animate().translationX(-W).setDuration(190).start();
            animate().translationX(0f).setDuration(190).withEndAction(new Runnable() {
                @Override public void run() { ppSwDropSkel(); ppSwMode = 2; }
            }).start();
        }
    };

    private boolean ppSwHandle(MotionEvent ev) {
        int a = ev.getActionMasked();
        if (ppSwMode == 3) return true;
        if (a == MotionEvent.ACTION_DOWN) {
            ppSwMode = 2;
            if (overlay || modal || giftOpen || CommentsSheet.cmtOpen) return false;
            if (!(getLayoutParams() instanceof FrameLayout.LayoutParams) || !(getParent() instanceof ViewGroup) || getWidth() <= 0) return false;
            if (ev.getRawX() < dp(getContext(), 28)) return false;
            if (ev.getY() > getHeight() - dp(getContext(), 90)) return false;
            ppSwMode = 0;
            ppSwX = ev.getRawX(); ppSwY = ev.getRawY(); ppSwLx = ppSwX; ppSwLt = ev.getEventTime(); ppSwV = 0f; ppSwDx = 0f;
            return false;
        }
        if (ppSwMode == 2) return false;
        if (ppSwMode == 0) {
            if (a == MotionEvent.ACTION_POINTER_DOWN) { ppSwMode = 2; return false; }
            if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) { ppSwMode = 2; return false; }
            if (a != MotionEvent.ACTION_MOVE) return false;
            float dx0 = ev.getRawX() - ppSwX, dy0 = ev.getRawY() - ppSwY, thr = dp(getContext(), 8);
            if (Math.abs(dx0) < thr && Math.abs(dy0) < thr) return false;
            if (dx0 > Math.abs(dy0) * 1.2f) { ppSwDir = 1; ppSwBegin(ev); }
            else if (-dx0 > Math.abs(dy0) * 1.2f && ppSwCanProfile() && ppSwX < getResources().getDisplayMetrics().widthPixels - dp(getContext(), 28)) { ppSwDir = -1; ppSwBegin(ev); }
            else { ppSwMode = 2; return false; }
        }
        if (a == MotionEvent.ACTION_MOVE) {
            float rawD = ev.getRawX() - ppSwX;
            float dx = ppSwDir > 0 ? Math.max(0f, rawD) : Math.min(0f, rawD);
            long t = ev.getEventTime();
            if (t > ppSwLt) ppSwV = (ev.getRawX() - ppSwLx) / (t - ppSwLt);
            ppSwLx = ev.getRawX(); ppSwLt = t; ppSwDx = dx;
            setTranslationX(dx);
            if (ppSwSkel != null) ppSwSkel.setTranslationX(ppSwDir > 0 ? dx - getWidth() : dx + getWidth());
            return true;
        }
        if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
            ppSwRelease(ev, a == MotionEvent.ACTION_UP);
            return true;
        }
        return true;
    }

    private void ppSwBegin(MotionEvent ev) {
        ppSwMode = 1;
        MotionEvent cx = MotionEvent.obtain(ev);
        cx.setAction(MotionEvent.ACTION_CANCEL);
        super.dispatchTouchEvent(cx);
        cx.recycle();
        try { getParent().requestDisallowInterceptTouchEvent(true); } catch (Throwable t) { }
        ppSwDropSkel();
        ViewGroup p = (ViewGroup) getParent();
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams((FrameLayout.LayoutParams) getLayoutParams());
        ppSwSkel = ppSwDir > 0 ? new PpSwSkel(getContext(), ppSwSkin) : new PpSwProf(getContext());
        ppSwHost = p;
        if (ppSwDir > 0) p.addView(ppSwSkel, Math.max(0, p.indexOfChild(this)), lp);
        else p.addView(ppSwSkel, p.getChildCount(), new FrameLayout.LayoutParams(-1, -1));
        ppSwSkel.setTranslationX(ppSwDir > 0 ? -getWidth() : getWidth());
    }

    private void ppSwRelease(MotionEvent ev, boolean up) {
        float W = getWidth(), d = getResources().getDisplayMetrics().density;
        float dx = Math.abs(ppSwDx);
        float vel = (ev.getEventTime() - ppSwLt > 80) ? 0f : ppSwV * ppSwDir;
        boolean commit = up && (W > 0 && (dx / W >= 0.14f || vel >= 0.22f * d));
        ppSwMode = 3;
        long dur = 190;
        if (commit) {
            float remain = Math.max(40f * d, W - dx);
            float v = Math.max(0f, vel);
            if (v > 0.05f * d) dur = Math.round(Math.min(190f, Math.max(170f, 2f * remain / v)));
        }
        ppSwAnimate(commit, dur);
    }

    private void ppSwAnimate(final boolean commit, long dur) {
        final float W = getWidth();
        final View sk = ppSwSkel;
        android.view.animation.Interpolator ip = new android.view.animation.DecelerateInterpolator(commit ? 1.4f : 1.8f);
        if (sk != null) sk.animate().translationX(commit ? 0f : -ppSwDir * W).setDuration(dur).setInterpolator(ip).start();
        animate().translationX(commit ? ppSwDir * W : 0f).setDuration(dur).setInterpolator(ip).withEndAction(new Runnable() {
            @Override public void run() {
                if (commit) {
                    if (ppSwDir < 0) { ppSwOpenProfile(); return; }
                    host.js("window._mpfNatSwipe&&window._mpfNatSwipe('feed')");
                    main.postDelayed(ppSwFailsafe, 1500);
                } else {
                    ppSwDropSkel();
                    ppSwMode = 2;
                }
            }
        }).start();
    }

    private void ppSwDropSkel() {
        View sk = ppSwSkel;
        ViewGroup h = ppSwHost;
        ppSwSkel = null;
        ppSwHost = null;
        if (sk != null && h != null) {
            try { sk.animate().cancel(); h.removeView(sk); } catch (Throwable t) { }
        }
    }

    private void ppSwOnClose() {
        try { animate().cancel(); } catch (Throwable t) { }
        final View sk = ppSwSkel;
        final ViewGroup h = ppSwHost;
        ppSwSkel = null;
        ppSwHost = null;
        ppSwMode = 2;
        if (sk != null && h != null) {
            try { sk.animate().cancel(); sk.setTranslationX(0f); } catch (Throwable t) { }
            main.postDelayed(new Runnable() {
                @Override public void run() { try { h.removeView(sk); } catch (Throwable t) { } }
            }, 260);
        }
    }

    void hostPause() {
        hostPaused = true;
        for (int i = 0; i < players.size(); i++) players.valueAt(i).p.setPlayWhenReady(false);
    }

    void hostResume() {
        hostPaused = false;
        if (shown) { SP sp = players.get(cur); if (sp != null) sp.play(); }
    }

    void close() {
        giftClose(false);
        setShown(false);
        releaseAll();
        main.removeCallbacksAndMessages(null);
        ppSwOnClose();
        items.clear();
        urlById.clear();
    }

    // ---------------- internals ----------------
    private void setShown(boolean v) {
        if (v == shown && (getVisibility() == VISIBLE) == v) return;
        shown = v;
        if (v) setTranslationX(0f);
        setVisibility(v ? VISIBLE : GONE);
        if (v) {
            SP sp = players.get(cur);
            if (sp != null) sp.play();
        } else {
            for (int i = 0; i < players.size(); i++) players.valueAt(i).p.setPlayWhenReady(false);
        }
    }

    private void applyFlagsAll() {
        for (int i = 0; i < slides.size(); i++) slides.valueAt(i).applyFlags();
    }

    private void releaseAll() {
        for (int i = 0; i < players.size(); i++) players.valueAt(i).release();
        players.clear();
    }

    private void activate(int pos) {
        if (pos < 0 || pos >= items.size()) return;
        cur = pos;
        for (int i = 0; i < players.size(); i++) {
            SP sp = players.valueAt(i);
            if (sp.idx != pos) sp.pause();
        }
        for (int i = 0; i < slides.size(); i++) slides.valueAt(i).pauseCircle.setVisibility(View.GONE);
        SP sp = players.get(pos);
        if (sp != null) {
            sp.startPrepare();
            if (sp.played && sp.startApplied) sp.p.seekTo(sp.startMs);
            sp.played = true;
            sp.play();
        }
        trimAndEnsure();
        updateSpinner(pos);
        host.js("window._mpfNatPage&&window._mpfNatPage(" + pos + ")");
    }

    private void trimAndEnsure() {
        for (int i = players.size() - 1; i >= 0; i--) {
            SP sp = players.valueAt(i);
            boolean stale = sp.idx < cur - 1 || sp.idx > cur + 1 || sp.idx >= items.size() || !items.get(sp.idx).id.equals(sp.itemId);
            if (stale) { sp.release(); players.removeAt(i); }
        }
        ensure(cur);
        ensure(cur + 1);
        ensure(cur - 1);
    }

    private void ensure(int i) {
        if (i < 0 || i >= items.size()) return;
        Item it = items.get(i);
        if (it.url == null) { ShortsLog.d(-1, "ensure(" + i + ") NO URL yet cur=" + cur); return; }
        SP sp = players.get(i);
        if (sp != null) return;
        ShortsLog.d(i, "create id=" + it.id + " url=" + it.url);
        sp = new SP(i, it.id, it.url);
        players.put(i, sp);
        attach(i);
        if (i == cur) { sp.startPrepare(); sp.played = true; sp.play(); }
    }

    private void attach(int i) {
        SP sp = players.get(i);
        Slide s = slides.get(i);
        if (sp == null || s == null || sp.dead) return;
        sp.p.setVideoTextureView(s.box.tv);
        if (sp.vw > 0) s.box.setVideo(sp.vw, sp.vh);
    }

    private void updateSpinner(int i) {
        Slide s = slides.get(i);
        if (s == null) return;
        SP sp = players.get(i);
        boolean busy = i == cur && (sp == null || sp.p.getPlaybackState() != Player.STATE_READY);
        s.spin.setVisibility(busy ? View.VISIBLE : View.GONE);
    }

    boolean canSave(int i) {
        if (i < 0 || i >= items.size()) return false;
        Item it = items.get(i);
        String u = it.url;
        if (u == null) return false;
        return it.isShort || u.contains("#pvclip") || u.contains("/pv/");
    }
    boolean saveShort(int i) { return saveShortAs(i, null); }
    boolean saveShortAs(int i, String savUser) {
        if (!canSave(i)) return false;
        Item it = items.get(i);
        ShortSaver.save(getContext(), it.id, it.url, (savUser != null && savUser.trim().length() > 0) ? savUser : it.user);
        return true;
    }

    private void togglePause(int i) {
        SP sp = players.get(i);
        Slide s = slides.get(i);
        if (sp == null) return;
        if (sp.p.getPlayWhenReady()) {
            sp.pause();
            if (s != null) s.pauseCircle.setVisibility(View.VISIBLE);
        } else {
            sp.play();
            if (s != null) s.pauseCircle.setVisibility(View.GONE);
        }
    }

    private int pendIdx = -1;
    private float pendF;
    private final Runnable seekRun = new Runnable() {
        @Override public void run() {
            SP sp = players.get(pendIdx);
            if (sp != null && sp.startApplied) {
                long t = sp.startMs + (long) (pendF * clipMs);
                ShortsLog.d(pendIdx, "seek -> " + t);
                sp.p.seekTo(t);
            }
        }
    };

    private void seekFrac(int i, float f) {
        pendIdx = i;
        pendF = f;
        main.removeCallbacks(seekRun);
        main.postDelayed(seekRun, 120);
    }

    private void watch(SP w) {
        if (w == null || w.dead || !w.prepared) return;
        long now = SystemClock.elapsedRealtime();
        int st = w.p.getPlaybackState();
        long buf = w.p.getBufferedPosition();
        if (st == Player.STATE_READY || st == Player.STATE_ENDED || buf != w.lastBuf || w.tStall == 0) {
            w.lastBuf = buf;
            w.tStall = now;
            return;
        }
        long limit = st == Player.STATE_IDLE ? 1500L : 20000L;
        if (now - w.tStall < limit) return;
        w.tStall = now;
        ShortsLog.d(w.idx, "WATCHDOG retry st" + st);
        dbg("#" + w.idx + " retry st" + st);
        w.p.stop();
        w.p.prepare();
    }

    private String snap() {
        StringBuilder b = new StringBuilder("SNAP cur=" + cur + " shown=" + shown + " n=" + players.size());
        for (int pi = cur - 1; pi <= cur + 3; pi++) {
            SP w = null;
            try { w = players.get(pi); } catch (Throwable t) { }
            if (w == null) continue;
            b.append(" | #").append(w.idx).append(" prep=").append(w.prepared).append(" dead=").append(w.dead);
            try { b.append(" st=").append(w.p.getPlaybackState()).append(" buf=").append(w.p.getBufferedPosition() / 1000).append("s pwr=").append(w.p.getPlayWhenReady()); } catch (Throwable t) { }
        }
        return b.toString();
    }

    private void stagger() {
        ShortsLog.d(-1, "stagger()");
        if (!shown) return;
        SP c = players.get(cur);
        if (c == null || c.dead || !c.prepared) return;
        long dur = c.p.getDuration();
        long ahead = c.p.getBufferedPosition() - c.p.getCurrentPosition();
        boolean cushion = c.p.getPlaybackState() == Player.STATE_READY && c.startApplied
            && (ahead >= 3000 || (dur != C.TIME_UNSET && c.p.getBufferedPosition() >= dur - 300));
        if (!cushion) return;
        SP n = players.get(cur + 1);
        if (n != null && !n.prepared) { n.startPrepare(); return; }
        if (n == null || n.p.getPlaybackState() == Player.STATE_READY) {
            SP pv = players.get(cur - 1);
            if (pv != null && !pv.prepared) pv.startPrepare();
        }
    }

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (shown) {
                SP sp = players.get(cur);
                if (sp != null && sp.startApplied) {
                    long el = sp.p.getCurrentPosition() - sp.startMs;
                    Slide s = slides.get(cur);
                    if (s != null) s.seek.setProgress(Math.max(0f, Math.min(1f, el / (float) clipMs)));
                    if (el >= clipMs && sp.p.getPlayWhenReady()) {
                        if (auto && cur + 1 < items.size()) pager.setCurrentItem(cur + 1, true);
                        else sp.p.seekTo(sp.startMs);
                    }
                }
            }
            stagger();
            ;
            if (ShortsLog.due()) ShortsLog.snap(snap());
            if (shown) { watch(players.get(cur)); watch(players.get(cur + 1)); }
            main.postDelayed(this, 200);
        }
    };

    // ---------------- one ExoPlayer per nearby slide ----------------
    final class SP implements Player.Listener {
        final int idx;
        final String itemId;
        final ExoPlayer p;
        boolean startApplied, played, want, dead, prepared;
        boolean preSet;
        long tPrep, tReady, tStall, lastBuf;
        long startMs;
        int vw, vh;

        SP(int idx, String itemId, String url) {
            this.idx = idx;
            this.itemId = itemId;
            DefaultLoadControl lc = new DefaultLoadControl.Builder().setBufferDurationsMs(2000, 8000, 300, 800).build();
            p = new ExoPlayer.Builder(getContext()).setMediaSourceFactory(new androidx.media3.exoplayer.source.DefaultMediaSourceFactory(NetFactory.getCached(getContext().getApplicationContext()))).setLoadControl(lc).setRenderersFactory(new androidx.media3.exoplayer.DefaultRenderersFactory(getContext()).setEnableDecoderFallback(true)).build();
            p.addListener(this);
            p.addListener(new androidx.media3.common.Player.Listener() {
                @Override public void onIsPlayingChanged(boolean hidePauseOnPlay) {
                    if (!hidePauseOnPlay) return;
                    try { Slide sl = slides.get(SP.this.idx); if (sl != null) sl.pauseCircle.setVisibility(View.GONE); } catch (Throwable t) { }
                }
            });
            p.addListener(new androidx.media3.common.Player.Listener() {
                @Override public void onPlaybackStateChanged(int st) {
                    String[] nm = {"?", "IDLE", "BUFFERING", "READY", "ENDED"};
                    ShortsLog.d(SP.this.idx, "state " + (st >= 0 && st < 5 ? nm[st] : "" + st) + " buf=" + p.getBufferedPosition() + " pos=" + p.getCurrentPosition());
                }
                @Override public void onIsLoadingChanged(boolean l) { ShortsLog.d(SP.this.idx, "loading=" + l + " buf=" + p.getBufferedPosition()); }
                @Override public void onPlayWhenReadyChanged(boolean w, int r) { ShortsLog.d(SP.this.idx, "playWhenReady=" + w + " reason=" + r); }
                @Override public void onRenderedFirstFrame() { ShortsLog.d(SP.this.idx, "FIRST FRAME"); }
                @Override public void onPlayerError(PlaybackException e) {
            ShortsLog.d(idx, "old-onPlayerError -> retry in 1500ms"); ShortsLog.d(SP.this.idx, "ERROR " + e.getErrorCodeName() + " cause=" + e.getCause()); }
            });
            p.addAnalyticsListener(new androidx.media3.exoplayer.analytics.AnalyticsListener() {
                @Override public void onLoadStarted(androidx.media3.exoplayer.analytics.AnalyticsListener.EventTime t, androidx.media3.exoplayer.source.LoadEventInfo li, androidx.media3.exoplayer.source.MediaLoadData md) {
                    ShortsLog.d(SP.this.idx, "load start");
                }
                @Override public void onLoadCompleted(androidx.media3.exoplayer.analytics.AnalyticsListener.EventTime t, androidx.media3.exoplayer.source.LoadEventInfo li, androidx.media3.exoplayer.source.MediaLoadData md) {
                    ShortsLog.d(SP.this.idx, "load done " + li.bytesLoaded + "B in " + li.loadDurationMs + "ms");
                }
                @Override public void onLoadCanceled(androidx.media3.exoplayer.analytics.AnalyticsListener.EventTime t, androidx.media3.exoplayer.source.LoadEventInfo li, androidx.media3.exoplayer.source.MediaLoadData md) {
                    ShortsLog.d(SP.this.idx, "load CANCELED after " + li.bytesLoaded + "B");
                }
                @Override public void onBandwidthEstimate(androidx.media3.exoplayer.analytics.AnalyticsListener.EventTime t, int ms, long bytes, long bps) {
                    ShortsLog.d(SP.this.idx, "bw est " + (bps / 1000) + "kbps");
                }
            });
            p.addAnalyticsListener(new androidx.media3.exoplayer.analytics.AnalyticsListener() {
                @Override public void onPlayerError(androidx.media3.exoplayer.analytics.AnalyticsListener.EventTime t, PlaybackException e) {
                    dbg("#" + SP.this.idx + " err " + e.getErrorCodeName());
                }
                @Override public void onLoadError(androidx.media3.exoplayer.analytics.AnalyticsListener.EventTime t, androidx.media3.exoplayer.source.LoadEventInfo li, androidx.media3.exoplayer.source.MediaLoadData md, java.io.IOException e, boolean canceled) {
                    dbg("#" + SP.this.idx + " loaderr " + e.getClass().getSimpleName());
                }
            });
            Item it0 = idx < items.size() ? items.get(idx) : null;
            long pre = (it0 != null && !it0.isShort) ? it0.preStartMs : 0L;
            if (pre > 0) { startMs = pre; preSet = true; p.setMediaItem(MediaItem.fromUri(url), pre); }
            else p.setMediaItem(MediaItem.fromUri(url));
            p.setPlayWhenReady(false);
        }

        private boolean decoderFail(PlaybackException e) {
            try {
                if (e.errorCode != PlaybackException.ERROR_CODE_DECODER_INIT_FAILED && e.errorCode != PlaybackException.ERROR_CODE_DECODING_FAILED) return false;
                for (int i = players.size() - 1; i >= 0; i--) {
                    SP w = players.valueAt(i);
                    if (w != SP.this && w.idx != cur) { w.release(); players.removeAt(i); }
                }
                ShortsLog.d(idx, "decoder failed -> freed other players, retry in 300ms");
                return true;
            } catch (Throwable t) { return false; }
        }

        void startPrepare() {
            ShortsLog.d(idx, "startPrepare");
            if (prepared || dead) return;
            prepared = true;
            tPrep = SystemClock.elapsedRealtime();
            p.prepare();
        }

        private void applyStart() {
            if (startApplied || dead) return;
            if (preSet) { startApplied = true; return; }
            long dur = p.getDuration();
            if (dur == C.TIME_UNSET || dur <= 0) return;
            startApplied = true;
            Item it = idx < items.size() ? items.get(idx) : null;
            if (it != null && !it.isShort) {
                startMs = Math.min((long) (dur * 0.27), Math.max(0L, dur - clipMs));
            }
            if (startMs > 0) p.seekTo(startMs);
        }

        @Override public void onTimelineChanged(Timeline t, int reason) { applyStart(); }

        @Override public void onPlaybackStateChanged(int st) {
            if (dead) return;
            if (st == Player.STATE_READY) {
                applyStart();
                startApplied = true;
                if (tReady == 0 && tPrep != 0) {
                    tReady = SystemClock.elapsedRealtime();
                    dbg("#" + idx + (idx == cur ? " cur" : " nbr") + " ready " + (tReady - tPrep) + "ms @" + (startMs / 1000) + "s");
                }
            }
            if (st == Player.STATE_READY && want && shown && !hostPaused) p.setPlayWhenReady(true);
            if (st == Player.STATE_ENDED && idx == cur) { boolean autoEnded = auto && cur + 1 < items.size(); if (autoEnded) { pager.setCurrentItem(cur + 1, true); } else { p.seekTo(startMs); p.setPlayWhenReady(true); } }
            updateSpinner(idx);
        }

        @Override public void onRenderedFirstFrame() {
            if (tReady != 0) dbg("#" + idx + " frame +" + (SystemClock.elapsedRealtime() - tReady) + "ms");
        }

        @Override public void onVideoSizeChanged(VideoSize v) {
            if (v.width <= 0 || v.height <= 0) return;
            int w = Math.round(v.width * v.pixelWidthHeightRatio), hh = v.height;
            if (v.unappliedRotationDegrees == 90 || v.unappliedRotationDegrees == 270) { int t = w; w = hh; hh = t; }
            vw = w;
            vh = hh;
            Slide s = slides.get(idx);
            if (s != null) s.box.setVideo(vw, vh);
        }

        @Override public void onPlayerError(PlaybackException e) {
            ShortsLog.d(idx, "old-onPlayerError -> retry in 1500ms");
            main.postDelayed(new Runnable() {
                @Override public void run() { if (!dead) { try { prepared = true; p.prepare(); } catch (Throwable t) { } } }
            }, decoderFail(e) ? 300 : 1500);
        }

        void play() { ShortsLog.d(idx, "play() startApplied=" + startApplied + " shown=" + shown + " hostPaused=" + hostPaused); want = true; if (startApplied && shown && !hostPaused) p.setPlayWhenReady(true); }
        void pause() { ShortsLog.d(idx, "pause()"); want = false; p.setPlayWhenReady(false); }
        void release() { ShortsLog.d(idx, "release()"); dead = true; try { p.removeListener(this); p.release(); } catch (Throwable t) { } }
    }

    // ---------------- pager plumbing ----------------
    final class Holder extends RecyclerView.ViewHolder {
        final Slide slide;
        int pos = -1;
        Holder(Slide s) { super(s); slide = s; }
    }

    final class Adapter extends RecyclerView.Adapter<Holder> {
        @Override public Holder onCreateViewHolder(ViewGroup parent, int type) {
            Slide s = new Slide(parent.getContext());
            s.setLayoutParams(new RecyclerView.LayoutParams(-1, -1));
            return new Holder(s);
        }
        @Override public void onBindViewHolder(Holder h, int pos) {
            h.pos = pos;
            slides.put(pos, h.slide);
            h.slide.bind(pos, items.get(pos));
            attach(pos);
            updateSpinner(pos);
        }
        @Override public void onBindViewHolder(Holder h, int pos, List<Object> payloads) {
            if (payloads == null || payloads.isEmpty()) { onBindViewHolder(h, pos); return; }
            if (pos < items.size()) h.slide.refresh(items.get(pos));
        }
        @Override public void onViewRecycled(Holder h) {
            if (slides.get(h.pos) == h.slide) {
                slides.remove(h.pos);
                SP sp = players.get(h.pos);
                if (sp != null && !sp.dead) sp.p.clearVideoTextureView(h.slide.box.tv);
            }
        }
        @Override public int getItemCount() { return items.size(); }
    }

    // ---------------- views ----------------
    static final class Ico extends View {
        private Path path;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private boolean filled = true;
        Ico(Context c, String d) {
            super(c);
            paint.setStrokeJoin(Paint.Join.ROUND);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setColor(Color.WHITE);
            setPathData(d);
        }
        void setPathData(String d) {
            try { path = PathParser.createPathFromPathData(d); } catch (Throwable t) { path = null; }
            invalidate();
        }
        void set(boolean filled, int color) { this.filled = filled; paint.setColor(color); invalidate(); }
        @Override protected void onDraw(Canvas cv) {
            if (path == null) return;
            float s = Math.min(getWidth(), getHeight()) / 24f;
            cv.save();
            cv.scale(s, s);
            paint.setStyle(filled ? Paint.Style.FILL : Paint.Style.STROKE);
            paint.setStrokeWidth(1.8f);
            cv.drawPath(path, paint);
            cv.restore();
        }
    }

    final class VideoBox extends FrameLayout {
        TextureView tv;
        int vw = 16, vh = 9, cw = 1, ch = 1;
        VideoBox(Context c) {
            super(c);
            tv = new TextureView(c);
            tv.setAlpha(0f);
            addView(tv, new LayoutParams(1, 1));
        }
        void setVideo(int w, int h2) {
            if (w <= 0 || h2 <= 0) return;
            vw = w;
            vh = h2;
            tv.setAlpha(1f);
            requestLayout();
        }
        @Override protected void onMeasure(int wm, int hm) {
            int W = MeasureSpec.getSize(wm), H = MeasureSpec.getSize(hm);
            setMeasuredDimension(W, H);
            float s = Math.min(W / (float) vw, H / (float) vh);
            cw = Math.max(1, Math.round(vw * s));
            ch = Math.max(1, Math.round(vh * s));
            tv.measure(MeasureSpec.makeMeasureSpec(cw, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(ch, MeasureSpec.EXACTLY));
        }
        @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
            int W = r - l, H = b - t;
            int x = (W - cw) / 2, y = (H - ch) / 2;
            tv.layout(x, y, x + cw, y + ch);
        }
    }

    final class SeekLine extends View {
        int idx = -1;
        float prog = 0f;
        Paint track = new Paint(Paint.ANTI_ALIAS_FLAG), fillP = new Paint(Paint.ANTI_ALIAS_FLAG);
        SeekLine(Context c) {
            super(c);
            track.setColor(0x40FFFFFF);
            fillP.setColor(GOLD);
        }
        void setProgress(float p) { prog = p; invalidate(); }
        @Override protected void onDraw(Canvas cv) {
            float cy = getHeight() / 2f, th = dp(getContext(), 2) / 2f, w = getWidth();
            cv.drawRect(0, cy - th, w, cy + th, track);
            cv.drawRect(0, cy - th, w * prog, cy + th, fillP);
            cv.drawCircle(w * prog, cy, dp(getContext(), 4.5f), fillP);
        }
        @Override public boolean onTouchEvent(MotionEvent e) {
            if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
            if (getWidth() <= 0) return true;
            float f = Math.max(0f, Math.min(1f, e.getX() / getWidth()));
            setProgress(f);
            int a = e.getActionMasked();
            if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_MOVE) seekFrac(idx, f);
            return true;
        }
    }

    final class Slide extends FrameLayout {
        int idx = -1;
        VideoBox box;
        View grad;
        TextView tvMeta, tvTitle, tvDesc, tvCta, tvLike, tvSave, tvSaveCnt, tvComCnt;
        Ico icLike, icSave, icAuto, icFull, icMenu;
        View icGiftR;
        LinearLayout ctaBtn, fullCol;
        FrameLayout backBtn, pauseCircle;
        ProgressBar spin;
        SeekLine seek;

        private TextView label(Context c, float sp) {
            TextView t = new TextView(c);
            t.setTextColor(Color.WHITE);
            t.setTextSize(sp);
            t.setTypeface(Typeface.DEFAULT_BOLD);
            return t;
        }

        private LinearLayout col(Context c, Ico ic, int size, View.OnClickListener l, TextView... ls) {
            LinearLayout col = new LinearLayout(c);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setGravity(Gravity.CENTER_HORIZONTAL);
            col.setPadding(dp(c, 6), dp(c, 8), dp(c, 6), dp(c, 8));
            col.addView(ic, new LinearLayout.LayoutParams(dp(c, size), dp(c, size)));
            for (TextView t : ls) col.addView(t, new LinearLayout.LayoutParams(-2, -2));
            col.setLayoutParams(new LinearLayout.LayoutParams(-2, -2));
            col.setOnClickListener(l);
            return col;
        }

        Slide(Context c) {
            super(c);
            setBackgroundColor(Color.BLACK);
            box = new VideoBox(c);
            addView(box, new LayoutParams(-1, -1));

            grad = new View(c);
            grad.setBackground(new GradientDrawable(GradientDrawable.Orientation.BOTTOM_TOP, new int[]{0xD9000000, 0x00000000}));
            addView(grad, new LayoutParams(-1, dp(c, 220), Gravity.BOTTOM));

            spin = new ProgressBar(c);
            spin.setIndeterminateTintList(ColorStateList.valueOf(GOLD));
            spin.setVisibility(GONE);
            addView(spin, new LayoutParams(dp(c, 40), dp(c, 40), Gravity.CENTER));

            pauseCircle = new FrameLayout(c);
            GradientDrawable pc = new GradientDrawable();
            pc.setShape(GradientDrawable.OVAL);
            pc.setColor(0x66000000);
            pauseCircle.setBackground(pc);
            Ico pi = new Ico(c, P_PLAY);
            pauseCircle.addView(pi, new LayoutParams(dp(c, 38), dp(c, 38), Gravity.CENTER));
            pauseCircle.setVisibility(GONE);
            addView(pauseCircle, new LayoutParams(dp(c, 72), dp(c, 72), Gravity.CENTER));

            LinearLayout right = new LinearLayout(c);
            right.setOrientation(LinearLayout.VERTICAL);
            right.setGravity(Gravity.CENTER_HORIZONTAL);
            LayoutParams rl = new LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.END);
            rl.rightMargin = dp(c, 8);
            rl.bottomMargin = dp(c, 72);
            addView(right, rl);
            // rail-align
            final LinearLayout railF = right;
            addOnLayoutChangeListener(new OnLayoutChangeListener() {
                @Override public void onLayoutChange(View v, int l, int t, int r, int b, int ol, int ot, int or2, int ob) {
                    try {
                        if (seek == null || icMenu == null) return;
                        if (seek.getHeight() == 0 || icMenu.getHeight() == 0) return;
                        if (seek.getVisibility() != VISIBLE || icMenu.getVisibility() != VISIBLE) return;
                        int[] sp = new int[2], fp = new int[2];
                        seek.getLocationOnScreen(sp);
                        icMenu.getLocationOnScreen(fp);
                        float slot = 0f;
                        if (icGiftR != null && icGiftR.isShown() && icGiftR.getHeight() > 0) {
                            int[] gp = new int[2];
                            icGiftR.getLocationOnScreen(gp);
                            slot = (fp[1] + icMenu.getHeight() / 2f) - (gp[1] + icGiftR.getHeight() / 2f);
                        }
                        float d = (sp[1] + seek.getHeight() / 2f - slot) - (fp[1] + icMenu.getHeight() / 2f);
                        if (Math.abs(d) > 1.5f) railF.setTranslationY(railF.getTranslationY() + d);
                    } catch (Throwable t2) { }
                }
            });

            icLike = new Ico(c, P_HEART);
            tvLike = label(c, 11);
            right.addView(col(c, icLike, 28, new OnClickListener() { @Override public void onClick(View v) { act("like", idx); } }, tvLike));

            Ico icShare = new Ico(c, P_SHARE);
            TextView tvShare = label(c, 11);
            tvShare.setText("Share");
            right.addView(col(c, icShare, 26, new OnClickListener() { @Override public void onClick(View v) { act("share", idx); } }, tvShare));

            icSave = new Ico(c, P_SAVE);
            tvSave = label(c, 11);
            tvSaveCnt = label(c, 10);
            tvSaveCnt.setAlpha(0.85f);
            right.addView(col(c, icSave, 26, new OnClickListener() { @Override public void onClick(View v) { act("save", idx); } }, tvSave, tvSaveCnt));

            icAuto = new Ico(c, P_AUTO_ON);
            TextView tvAuto = label(c, 11);
            tvAuto.setText("Auto");
            icMenu = new Ico(c, "M3 18h18v-2H3v2zm0-5h18v-2H3v2zm0-7v2h18V6H3z");
            TextView tvMenu = label(c, 11);
            tvMenu.setText("Menu");
            right.addView(col(c, icMenu, 26, new OnClickListener() { @Override public void onClick(View v) { showMenu(false); } }, tvMenu));

            icFull = new Ico(c, P_FULL_IN);
            TextView tvFull = label(c, 11);
            tvFull.setText("Full");
            fullCol = col(c, icFull, 26, new OnClickListener() { @Override public void onClick(View v) { act("full", idx); } }, tvFull);
            right.addView(fullCol);

            Ico icGift = new Ico(c, P_GIFT);
            TextView tvGift = label(c, 11);
            tvGift.setText("Gift");
            icGiftR = icGift;
            right.addView(col(c, icGift, 26, new OnClickListener() { @Override public void onClick(View v) { giftShow(idx); } }, tvGift));

            final View.OnClickListener prof = new View.OnClickListener() { @Override public void onClick(View v) { act("profile", idx); } };
            avatarBox = new FrameLayout(c);
            GradientDrawable abg = new GradientDrawable();
            abg.setShape(GradientDrawable.OVAL);
            abg.setColor(0xFF2A2A2A);
            abg.setStroke(dp(c, 2), Color.WHITE);
            avatarBox.setBackground(abg);
            avatarBox.setPadding(dp(c, 2), dp(c, 2), dp(c, 2), dp(c, 2));
            avatarLetter = new TextView(c);
            avatarLetter.setTextColor(Color.WHITE);
            avatarLetter.setTextSize(18);
            avatarLetter.setTypeface(Typeface.DEFAULT_BOLD);
            avatarLetter.setGravity(Gravity.CENTER);
            avatarBox.addView(avatarLetter, new LayoutParams(-1, -1));
            avatarIv = new android.widget.ImageView(c);
            avatarIv.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);
            avatarIv.setClipToOutline(true);
            avatarIv.setOutlineProvider(new android.view.ViewOutlineProvider() {
                @Override public void getOutline(View v, android.graphics.Outline o) { o.setOval(0, 0, v.getWidth(), v.getHeight()); }
            });
            avatarBox.addView(avatarIv, new LayoutParams(-1, -1));
            avatarBox.setOnClickListener(prof);
            avatarBox.setVisibility(GONE);

            Ico icCom = new Ico(c, P_COMMENT);
            TextView tvCom = label(c, 11);
            tvCom.setText("Comment");
            tvComCnt = label(c, 10);
            tvComCnt.setAlpha(0.85f);
            commentsCol = col(c, icCom, 26, new OnClickListener() { @Override public void onClick(View v) { act("comments", idx); } }, tvCom, tvComCnt);
            View[] oc = new View[right.getChildCount()];
            for (int k = 0; k < oc.length; k++) oc[k] = right.getChildAt(k);
            right.removeAllViews();
            LinearLayout.LayoutParams avl = new LinearLayout.LayoutParams(dp(c, 48), dp(c, 58));
            avl.bottomMargin = dp(c, 6);
            avatarWrap = new FrameLayout(c);
            avatarWrap.setClipChildren(false);
            avatarWrap.addView(avatarBox, new android.widget.FrameLayout.LayoutParams(dp(c, 48), dp(c, 48), Gravity.TOP | Gravity.CENTER_HORIZONTAL));
            plusBadge = new FrameLayout(c);
            GradientDrawable pbg = new GradientDrawable();
            pbg.setShape(GradientDrawable.OVAL);
            pbg.setColor(GOLD);
            plusBadge.setBackground(pbg);
            final View plusView = new View(c) {
                @Override protected void onDraw(android.graphics.Canvas cv) {
                    android.graphics.Paint pp = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
                    pp.setColor(0xFF111111);
                    pp.setStrokeWidth(dp(getContext(), 2f));
                    pp.setStrokeCap(android.graphics.Paint.Cap.ROUND);
                    float w = getWidth(), h = getHeight(), a = w * 0.26f;
                    if (getTag() != null) { cv.drawLine(w * 0.28f, h * 0.52f, w * 0.44f, h * 0.68f, pp); cv.drawLine(w * 0.44f, h * 0.68f, w * 0.74f, h * 0.34f, pp); return; }
                    cv.drawLine(w / 2f, h / 2f - a, w / 2f, h / 2f + a, pp);
                    cv.drawLine(w / 2f - a, h / 2f, w / 2f + a, h / 2f, pp);
                }
            };
            plusBadge.addView(plusView, new android.widget.FrameLayout.LayoutParams(-1, -1));
            plusBadge.setOnClickListener(new OnClickListener() { @Override public void onClick(View v) {
                if (plusAnim) return;
                plusAnim = true;
                act("follow", idx);
                plusView.setTag("c");
                plusView.invalidate();
                plusBadge.postDelayed(new Runnable() { @Override public void run() {
                    if (!plusAnim) return;
                    plusBadge.animate().alpha(0f).setDuration(350).withEndAction(new Runnable() { @Override public void run() {
                        plusAnim = false;
                        plusView.setTag(null);
                        plusView.invalidate();
                        plusBadge.setAlpha(1f);
                        plusBadge.setVisibility(GONE);
                        if (curItem != null) applyCreator(curItem);
                    } }).start();
                } }, 650);
            } });
            plusBadge.setVisibility(GONE);
            avatarWrap.addView(plusBadge, new android.widget.FrameLayout.LayoutParams(dp(c, 20), dp(c, 20), Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL));
            avatarWrap.setVisibility(GONE);
            right.addView(avatarWrap, avl);
            if (oc.length == 5) {
                right.addView(oc[0]);
                right.addView(oc[1]);
                right.addView(commentsCol);
                right.addView(oc[2]);
                if (oc.length > 5) right.addView(oc[5]);
                right.addView(oc[3]);
                right.addView(oc[4]);
            } else {
                right.addView(oc[0]);
                right.addView(oc[1]);
                right.addView(commentsCol);
                right.addView(oc[2]);
                if (oc.length > 5) right.addView(oc[5]);
                right.addView(oc[3]);
                right.addView(oc[4]);
            }

            LinearLayout info = new LinearLayout(c);
            info.setOrientation(LinearLayout.VERTICAL);
            LayoutParams il = new LayoutParams(-1, -2, Gravity.BOTTOM);
            il.leftMargin = dp(c, 16);
            il.rightMargin = dp(c, 64);
            il.bottomMargin = dp(c, 22);
            addView(info, il);

            tvUser = label(c, 14);
            tvUser.setShadowLayer(6f, 0f, 2f, 0x99000000);
            tvUser.setPadding(0, dp(c, 6), dp(c, 12), dp(c, 4));
            tvUser.setOnClickListener(prof);
            tvUser.setVisibility(GONE);
            info.addView(tvUser, new LinearLayout.LayoutParams(-2, -2));

            tvMeta = label(c, 11);
            tvMeta.setTextColor(GOLD);
            tvMeta.setLetterSpacing(0.06f);
            info.addView(tvMeta, new LinearLayout.LayoutParams(-2, -2));

            tvTitle = label(c, 18);
            tvTitle.setShadowLayer(6f, 0f, 2f, 0x99000000);
            info.addView(tvTitle, new LinearLayout.LayoutParams(-2, -2));

            tvDesc = new TextView(c);
            tvDesc.setTextColor(0xD9FFFFFF);
            tvDesc.setTextSize(13);
            tvDesc.setMaxLines(2);
            tvDesc.setEllipsize(TextUtils.TruncateAt.END);
            info.addView(tvDesc, new LinearLayout.LayoutParams(-2, -2));
            tvDesc.setOnClickListener(new OnClickListener() {
                @Override public void onClick(View v) {
                    tvDesc.setMaxLines(tvDesc.getMaxLines() > 2 ? 2 : Integer.MAX_VALUE);
                }
            });

            ctaBtn = new LinearLayout(c);
            ctaBtn.setOrientation(LinearLayout.HORIZONTAL);
            ctaBtn.setGravity(Gravity.CENTER);
            GradientDrawable cb = new GradientDrawable();
            cb.setCornerRadius(dp(c, 10));
            cb.setColor(0x66282828);
            ctaBtn.setBackground(cb);
            ctaBtn.setPadding(dp(c, 16), dp(c, 10), dp(c, 16), dp(c, 10));
            icCta = new Ico(c, P_PLAY);
            ctaBtn.addView(icCta, new LinearLayout.LayoutParams(dp(c, 18), dp(c, 18)));
            tvCta = label(c, 14);
            LinearLayout.LayoutParams tcl = new LinearLayout.LayoutParams(-2, -2);
            tcl.leftMargin = dp(c, 6);
            ctaBtn.addView(tvCta, tcl);
            ctaBtn.setOnClickListener(new OnClickListener() {
                @Override public void onClick(View v) {
                    if (!ctaOpen) { ctaOpen = true; applyCta(); }
                    else act("watch", idx);
                }
            });
            LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(-1, -2);
            cl.topMargin = dp(c, 8);
            info.addView(ctaBtn, cl);

            seek = new SeekLine(c);
            LinearLayout.LayoutParams sk = new LinearLayout.LayoutParams(-1, dp(c, 14));
            sk.topMargin = dp(c, 6);
            info.addView(seek, sk);

            backBtn = new FrameLayout(c);
            GradientDrawable bb = new GradientDrawable();
            bb.setShape(GradientDrawable.OVAL);
            bb.setColor(0x80000000);
            backBtn.setBackground(bb);
            backBtn.addView(new Ico(c, P_BACK), new LayoutParams(dp(c, 26), dp(c, 26), Gravity.CENTER));
            LayoutParams bl = new LayoutParams(dp(c, 42), dp(c, 42), Gravity.TOP | Gravity.START);
            bl.topMargin = dp(c, 12);
            bl.leftMargin = dp(c, 12);
            backBtn.setOnClickListener(new OnClickListener() { @Override public void onClick(View v) { act("back", idx); } });
            backBtn.setVisibility(GONE);
            addView(backBtn, bl);

            speedPill = new LinearLayout(c);
            speedPill.setOrientation(LinearLayout.HORIZONTAL);
            speedPill.setGravity(Gravity.CENTER_VERTICAL);
            TextView sv = label(c, 14);
            sv.setText("3x");
            sv.setShadowLayer(6f, 0f, 2f, 0x99000000);
            speedPill.addView(sv, new LinearLayout.LayoutParams(-2, -2));
            for (int q = 0; q < 2; q++) {
                LinearLayout.LayoutParams ql = new LinearLayout.LayoutParams(dp(c, 14), dp(c, 14));
                if (q == 0) ql.leftMargin = dp(c, 6);
                speedPill.addView(new Ico(c, P_PLAY), ql);
            }
            speedPill.setVisibility(GONE);
            LayoutParams spl = new LayoutParams(-2, -2, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
            spl.topMargin = dp(c, 72);
            addView(speedPill, spl);

            final GestureDetector g = new GestureDetector(c, new GestureDetector.SimpleOnGestureListener() {
                @Override public void onLongPress(MotionEvent e) {
                    float w = getWidth(), x = e.getX();
                    if (x > w * 0.22f && x < w * 0.78f) {
                        try { performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS); } catch (Throwable t2) { }
                        showMenu(true);
                    }
                }
                @Override public boolean onDown(MotionEvent e) { return true; }
                @Override public boolean onSingleTapConfirmed(MotionEvent e) { if (SystemClock.uptimeMillis() - lastHeart < 600) { spawnHeart(e.getX(), e.getY()); return true; } togglePause(idx); return true; }
                @Override public boolean onDoubleTap(MotionEvent e) { boolean again = SystemClock.uptimeMillis() - lastHeart < 600; if (!again) act("dbl", idx); spawnHeart(e.getX(), e.getY()); return true; }
            });
            setOnTouchListener(new OnTouchListener() {
                @Override public boolean onTouch(View v, MotionEvent e) { g.onTouchEvent(e); return true; }
            });
        }

        private android.widget.PopupWindow menuPop;

        private View menuRow(Context c, String label, String path, String state, boolean on, final Runnable go) {
            LinearLayout r = new LinearLayout(c);
            r.setOrientation(LinearLayout.HORIZONTAL);
            r.setGravity(Gravity.CENTER_VERTICAL);
            r.setPadding(dp(c, 16), dp(c, 13), dp(c, 16), dp(c, 13));
            Ico ic = new Ico(c, path);
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(c, 22), dp(c, 22));
            ilp.rightMargin = dp(c, 14);
            r.addView(ic, ilp);
            TextView a = new TextView(c);
            a.setText(label);
            a.setTextColor(Color.WHITE);
            a.setTextSize(15);
            r.addView(a, new LinearLayout.LayoutParams(0, -2, 1f));
            if (state.length() > 0) {
                TextView b = new TextView(c);
                b.setText(state);
                b.setTextColor(on ? GOLD : 0xFF9AA0AC);
                b.setTextSize(14);
                b.setTypeface(Typeface.DEFAULT_BOLD);
                r.addView(b, new LinearLayout.LayoutParams(-2, -2));
            }
            r.setOnClickListener(new OnClickListener() {
                @Override public void onClick(View v) {
                    try { if (menuPop != null) menuPop.dismiss(); } catch (Throwable t) { }
                    go.run();
                }
            });
            return r;
        }

        void showMenu(boolean center) {
            try {
                final Context c = getContext();
                if (menuPop != null && menuPop.isShowing()) { menuPop.dismiss(); return; }
                LinearLayout card = new LinearLayout(c);
                card.setOrientation(LinearLayout.VERTICAL);
                GradientDrawable bg = new GradientDrawable();
                bg.setColor(0xF2202020);
                bg.setCornerRadius(dp(c, 16));
                card.setBackground(bg);
                card.setPadding(dp(c, 4), dp(c, 6), dp(c, 4), dp(c, 6));
                card.addView(menuRow(c, "Auto-scroll", auto ? P_AUTO_ON : P_AUTO_OFF, auto ? "On" : "Off", auto, new Runnable() { @Override public void run() { act("auto", idx); } }));
                if (!overlay || full) card.addView(menuRow(c, full ? "Exit full screen" : "Full screen", full ? P_FULL_OUT : P_FULL_IN, "", false, new Runnable() { @Override public void run() { act("full", idx); } }));
                final android.widget.PopupWindow pw = new android.widget.PopupWindow(card, dp(c, 230), -2, true);
                pw.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0x00000000));
                pw.setOutsideTouchable(true);
                pw.setElevation(dp(c, 10));
                menuPop = pw;
                if (center) pw.showAtLocation(this, Gravity.CENTER, 0, 0);
                else {
                    int[] me = new int[2], ip = new int[2];
                    getLocationOnScreen(me);
                    icMenu.getLocationOnScreen(ip);
                    int up = (me[1] + getHeight()) - ip[1] + dp(c, 8);
                    pw.showAtLocation(this, Gravity.BOTTOM | Gravity.END, dp(c, 72), up);
                }
            } catch (Throwable t) { }
        }

        long lastHeart = 0;

        void spawnHeart(float x, float y) {
            lastHeart = SystemClock.uptimeMillis();
            Context c = getContext();
            final android.graphics.Path heartPath = androidx.core.graphics.PathParser.createPathFromPathData(P_HEART);
            final android.graphics.Paint heartPaint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
            heartPaint.setColor(0xFFFE2C55);
            heartPaint.setShadowLayer(dp(c, 5), 0, dp(c, 2), 0x55000000);
            final View h = new View(c) {
                @Override protected void onDraw(android.graphics.Canvas cv) {
                    float sc = getWidth() / 24f;
                    cv.save(); cv.scale(sc, sc);
                    cv.drawPath(heartPath, heartPaint);
                    cv.restore();
                }
            };
            h.setLayerType(View.LAYER_TYPE_SOFTWARE, null);
            
            
            
            
            
            LayoutParams lp = new LayoutParams(-2, -2, Gravity.TOP | Gravity.START);
            lp.width = dp(c, 84); lp.height = dp(c, 84); lp.leftMargin = Math.round(x) - dp(c, 42);
            lp.topMargin = Math.round(y) - dp(c, 60);
            h.setLayoutParams(lp);
            h.setRotation((float) (Math.random() * 50 - 25));
            h.setScaleX(0f); h.setScaleY(0f);
            h.setClickable(false);
            addView(h);
            h.animate().scaleX(1.3f).scaleY(1.3f).setDuration(140).withEndAction(new Runnable() {
                @Override public void run() {
                    h.animate().scaleX(1f).scaleY(1f).setDuration(100).withEndAction(new Runnable() {
                        @Override public void run() {
                            h.animate().translationY(-dp(h.getContext(), 100)).alpha(0f).setDuration(550).withEndAction(new Runnable() {
                                @Override public void run() { try { removeView(h); } catch (Throwable t) { } }
                            }).start();
                        }
                    }).start();
                }
            }).start();
        }

        Ico icCta;
        boolean ctaOpen;
        int ctaMode = -1, ctaW = -1;

        void applyCta() {
            Context c = getContext();
            ViewGroup info = (ViewGroup) ctaBtn.getParent();
            if (info == null) return;
            int pw = info.getWidth();
            int mode = ctaOpen ? 2 : 1;
            int w = mode == 2 ? (pw > 0 ? Math.round(pw * 0.9f) : -1) : -1;
            if (mode == ctaMode && w == ctaW) return;
            ctaMode = mode;
            ctaW = w;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            int isz = dp(c, mode == 1 ? 28 : 18);
            icCta.setLayoutParams(new LinearLayout.LayoutParams(isz, isz));
            if (mode == 0) {
                int want = info.indexOfChild(tvDesc) + 1;
                if (info.indexOfChild(ctaBtn) != want) { info.removeView(ctaBtn); info.addView(ctaBtn, want); }
                lp.topMargin = dp(c, 8);
                ctaBtn.setPadding(dp(c, 16), dp(c, 10), dp(c, 16), dp(c, 10));
                tvCta.setVisibility(VISIBLE);
            } else {
                if (info.indexOfChild(ctaBtn) != 0) { info.removeView(ctaBtn); info.addView(ctaBtn, 0); }
                lp.bottomMargin = dp(c, 10);
                if (mode == 1) {
                    lp.width = dp(c, 46);
                    lp.height = dp(c, 46);
                    ctaBtn.setPadding(0, 0, 0, 0);
                    tvCta.setVisibility(GONE);
                } else {
                    lp.width = w;
                    ctaBtn.setPadding(dp(c, 16), dp(c, 10), dp(c, 16), dp(c, 10));
                    tvCta.setVisibility(VISIBLE);
                }
            }
            ctaBtn.setLayoutParams(lp);
            LinearLayout.LayoutParams skp = (LinearLayout.LayoutParams) seek.getLayoutParams();
            skp.topMargin = dp(c, mode == 0 ? 6 : 24);
            seek.setLayoutParams(skp);
        }

        FrameLayout avatarBox;
        FrameLayout avatarWrap;
        FrameLayout plusBadge;
        boolean plusAnim;
        Item curItem;
        android.widget.ImageView avatarIv;
        TextView avatarLetter, tvUser;
        LinearLayout commentsCol;
        LinearLayout speedPill;
        boolean holding;
        float downX, downY;
        long downT;
        final int slop = android.view.ViewConfiguration.get(getContext()).getScaledTouchSlop();

        private final Runnable holdRun = new Runnable() {
            @Override public void run() {
                holding = true;
                MotionEvent cx = MotionEvent.obtain(downT, SystemClock.uptimeMillis(), MotionEvent.ACTION_CANCEL, downX, downY, 0);
                superDispatch(cx);
                cx.recycle();
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                setSpeed(3f);
            }
        };

        private boolean superDispatch(MotionEvent e) { return super.dispatchTouchEvent(e); }

        private void setSpeed(float f) {
            SP sp = players.get(idx);
            if (sp != null && !sp.dead) {
                try { sp.p.setPlaybackParameters(new androidx.media3.common.PlaybackParameters(f)); } catch (Throwable t) { }
            }
            speedPill.setVisibility(f > 1f ? VISIBLE : GONE);
            ShortsLog.d(idx, "speed " + f);
        }

        private boolean onSeekBar(MotionEvent e) {
            int[] l = new int[2];
            seek.getLocationOnScreen(l);
            float pad = dp(getContext(), 14);
            return e.getRawY() >= l[1] - pad && e.getRawY() <= l[1] + seek.getHeight() + pad;
        }

        @Override public boolean dispatchTouchEvent(MotionEvent e) {
            int a = e.getActionMasked();
            if (a == MotionEvent.ACTION_DOWN) {
                holding = false;
                removeCallbacks(holdRun);
                float x = e.getX(), w = getWidth();
                if ((x < w * 0.3f || x > w * 0.7f) && !onSeekBar(e)) {
                    downX = e.getX(); downY = e.getY(); downT = e.getDownTime();
                    postDelayed(holdRun, 220);
                }
            } else if (a == MotionEvent.ACTION_MOVE && !holding) {
                if (Math.abs(e.getX() - downX) > slop || Math.abs(e.getY() - downY) > slop) removeCallbacks(holdRun);
            } else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
                removeCallbacks(holdRun);
                if (holding) { holding = false; setSpeed(1f); return true; }
            }
            if (holding) return true;
            return super.dispatchTouchEvent(e);
        }

        @Override protected void onSizeChanged(int w, int h2, int ow, int oh) {
            super.onSizeChanged(w, h2, ow, oh);
            ViewGroup.LayoutParams lp = grad.getLayoutParams();
            lp.height = Math.round(h2 * 0.4f);
            grad.setLayoutParams(lp);
        }

        void bind(int i, Item it) {
            idx = i;
            seek.idx = i;
            seek.setProgress(0f);
            box.tv.setAlpha(0f);
            pauseCircle.setVisibility(GONE);
            tvDesc.setMaxLines(2);
            ctaOpen = false;
            holding = false;
            removeCallbacks(holdRun);
            speedPill.setVisibility(GONE);
            refresh(it);
            applyFlags();
        }

        void refresh(Item it) {
            tvMeta.setText(it.meta.toUpperCase());
            tvMeta.setVisibility(it.meta.isEmpty() ? GONE : VISIBLE);
            tvTitle.setText(it.title);
            tvDesc.setText(it.desc);
            tvDesc.setVisibility(it.desc.isEmpty() ? GONE : VISIBLE);
            tvCta.setText(it.cta);
            ctaBtn.setVisibility(it.cta.isEmpty() ? GONE : VISIBLE);
            icLike.set(it.liked, it.liked ? RED : Color.WHITE);
            tvLike.setText(it.likeCount);
            icSave.set(it.saved, it.saved ? GOLD : Color.WHITE);
            tvSave.setText(it.saveLabel);
            tvSave.setTextColor(it.saved ? GOLD : Color.WHITE);
            tvSaveCnt.setText(it.saveCount);
            tvComCnt.setText(it.commentCount);
            applyCreator(it);
        }

        void applyCreator(Item it) {
            boolean has = it.user != null && !it.user.isEmpty();
            tvUser.setText(has ? "@" + it.user : "");
            tvUser.setVisibility(has ? VISIBLE : GONE);
            avatarBox.setVisibility((has || it.studio) ? VISIBLE : GONE);
            avatarWrap.setVisibility((has || it.studio) ? VISIBLE : GONE);
            if (plusAnim && curItem != null && curItem.id != null && !curItem.id.equals(it.id)) {
                plusBadge.animate().cancel();
                plusAnim = false;
                plusBadge.setAlpha(1f);
                plusBadge.getChildAt(0).setTag(null);
                plusBadge.getChildAt(0).invalidate();
            }
            curItem = it;
            if (!plusAnim) plusBadge.setVisibility((has && it.plus) ? VISIBLE : GONE);
            avatarLetter.setText(has ? it.user.substring(0, 1).toUpperCase() : "");
            if (!has) { avatarIv.setTag(""); avatarIv.setImageDrawable(null); return; }
            final String u = it.avatar == null ? "" : it.avatar;
            avatarIv.setTag(u);
            avatarIv.setImageDrawable(null);
            avatarLetter.setVisibility(VISIBLE);
            if (u.isEmpty()) return;
            android.graphics.Bitmap cb = AV_CACHE.get(u);
            if (cb != null) { avatarIv.setImageBitmap(cb); avatarLetter.setVisibility(GONE); return; }
            new Thread(new Runnable() {
                @Override public void run() {
                    try {
                        java.net.HttpURLConnection hc = (java.net.HttpURLConnection) new java.net.URL(u).openConnection();
                        hc.setConnectTimeout(8000);
                        hc.setReadTimeout(8000);
                        java.io.InputStream is = hc.getInputStream();
                        android.graphics.Bitmap bm = android.graphics.BitmapFactory.decodeStream(is);
                        is.close();
                        if (bm == null) return;
                        if (bm.getWidth() > 192) bm = android.graphics.Bitmap.createScaledBitmap(bm, 192, Math.max(1, Math.round(bm.getHeight() * 192f / bm.getWidth())), true);
                        final android.graphics.Bitmap fb = bm;
                        AV_CACHE.put(u, fb);
                        avatarIv.post(new Runnable() { @Override public void run() { if (u.equals(avatarIv.getTag())) { avatarIv.setImageBitmap(fb); avatarLetter.setVisibility(GONE); } } });
                    } catch (Throwable t) { }
                }
            }).start();
        }

        void applyFlags() {
            icAuto.setPathData(auto ? P_AUTO_ON : P_AUTO_OFF);
            icFull.setPathData(full ? P_FULL_OUT : P_FULL_IN);
            fullCol.setVisibility(GONE);
            backBtn.setVisibility(overlay ? VISIBLE : GONE);
            applyCta();
        }
    }
}
