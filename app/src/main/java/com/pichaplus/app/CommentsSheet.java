package com.pichaplus.app;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.InputFilter;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextWatcher;
import android.text.style.ForegroundColorSpan;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;

final class CommentsSheet {
    private static final String HP = "M12 21.35l-1.45-1.32C5.4 15.36 2 12.28 2 8.5 2 5.42 4.42 3 7.5 3c1.74 0 3.41.81 4.5 2.09C13.09 3.81 14.76 3 16.5 3 19.58 3 22 5.42 22 8.5c0 3.78-3.4 6.86-8.55 11.54L12 21.35z";
    private static final String P_UP = "M12 19V5M5 12l7-7 7 7";
    private static final String P_EDIT = "M3 17.25V21h3.75L17.81 9.94l-3.75-3.75L3 17.25zM20.71 7.04c.39-.39.39-1.02 0-1.41l-2.34-2.34c-.39-.39-1.02-.39-1.41 0l-1.83 1.83 3.75 3.75 1.83-1.83z";
    private static final String P_DEL = "M6 19c0 1.1.9 2 2 2h8c1.1 0 2-.9 2-2V7H6v12zM19 4h-3.5l-1-1h-5l-1 1H5v2h14V4z";
    private static final HashMap<String, Bitmap> AV = new HashMap<>();

    private interface CB { void done(JSONObject j); }

    private final Context ctx;
    private final NativeShortsView.Host host;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final ArrayList<JSONObject> items = new ArrayList<>();
    private final HashMap<String, ArrayList<JSONObject>> reps = new HashMap<>();
    private final HashSet<String> opened = new HashSet<>();
    private final HashMap<String, LinearLayout> likeViews = new HashMap<>();
    private Dialog dlg;
    private String key = "", token = "", api = "";
    private JSONArray emo;
    private int total;
    private boolean more, loading, busy, loaded, alive, sendOn;
    private String replyId, replyName, editId, delId;
    private TextView count, rbText;
    private LinearLayout rb, list;
    private EditText input;
    private CmtIco sendBtn;
    private ScrollView scroll;
    private FrameLayout confirm;

    CommentsSheet(Context c, NativeShortsView.Host h) { ctx = c; host = h; }

    private int dp(float v) { return Math.round(v * ctx.getResources().getDisplayMetrics().density); }
    private static String s(JSONObject o, String k) { Object v = o == null ? null : o.opt(k); return (v == null || v == JSONObject.NULL) ? "" : String.valueOf(v); }
    private static boolean truthy(JSONObject o, String k) {
        Object v = o == null ? null : o.opt(k);
        if (v instanceof Boolean) return (Boolean) v;
        if (v instanceof Number) return ((Number) v).intValue() != 0;
        if (v instanceof String) { String t = (String) v; return t.length() > 0 && !t.equals("false") && !t.equals("0"); }
        return false;
    }
    private static void put(JSONObject o, String k, Object v) { try { o.put(k, v); } catch (Throwable t) { } }
    private static JSONObject jo(Object... kv) { JSONObject o = new JSONObject(); for (int i = 0; i + 1 < kv.length; i += 2) put(o, (String) kv[i], kv[i + 1]); return o; }
    private TextView tv(String t, float sp, int color, boolean bold) {
        TextView v = new TextView(ctx);
        v.setText(t); v.setTextSize(sp); v.setTextColor(color);
        if (bold) v.setTypeface(Typeface.DEFAULT_BOLD);
        return v;
    }
    private View line() { View v = new View(ctx); v.setBackgroundColor(0xFFEEEEEE); return v; }
    private void toast(String m) { try { Toast.makeText(ctx, m, Toast.LENGTH_SHORT).show(); } catch (Throwable t) { } }
    private static String fmtN(int n) {
        if (n >= 1000000) return String.format(Locale.US, "%.1f", n / 1e6).replace(".0", "") + "M";
        if (n >= 1000) return String.format(Locale.US, "%.1f", n / 1e3).replace(".0", "") + "K";
        return String.valueOf(n);
    }
    private static long parse(String s) {
        try {
            if (s == null || s.isEmpty()) return 0;
            String t = s.trim().replace(' ', 'T');
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("^(\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2})(?:\\.\\d+)?(Z|[+-]\\d{2}(?::?\\d{2})?)?$").matcher(t);
            if (!m.find()) return 0;
            String z = m.group(2);
            if (z == null || z.equals("Z")) z = "+0000"; else { z = z.replace(":", ""); if (z.length() == 3) z += "00"; }
            return new java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssZ", Locale.US).parse(m.group(1) + z).getTime();
        } catch (Throwable e) { return 0; }
    }
    private static String ago(String iso) {
        long t = parse(iso); if (t == 0) return "";
        double sec = Math.max(0, (System.currentTimeMillis() - t) / 1000.0);
        if (sec < 60) return "now";
        double m = sec / 60; if (m < 60) return (int) Math.floor(m) + "m ago";
        double h = m / 60; if (h < 24) return (int) Math.floor(h) + "h ago";
        double d = h / 24; if (d < 7) return (int) Math.floor(d) + "d ago";
        if (d < 30) return (int) Math.floor(d / 7) + "w ago";
        return (int) Math.floor(d / 30) + "mo ago";
    }
    private static String nowIso() {
        java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US);
        f.setTimeZone(java.util.TimeZone.getTimeZone("UTC"));
        return f.format(new java.util.Date());
    }
    private static byte[] readAll(java.io.InputStream in) throws java.io.IOException {
        java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream();
        byte[] b = new byte[8192]; int n;
        while ((n = in.read(b)) != -1) o.write(b, 0, n);
        in.close();
        return o.toByteArray();
    }

    static final class CmtIco extends View {
        private final Path p;
        private final Paint pt = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int inset;
        CmtIco(Context c, String d, boolean stroke, int color, float sw, int inset) {
            super(c);
            this.inset = inset;
            p = androidx.core.graphics.PathParser.createPathFromPathData(d);
            pt.setStrokeWidth(sw); pt.setStrokeCap(Paint.Cap.ROUND); pt.setStrokeJoin(Paint.Join.ROUND);
            set(stroke, color);
        }
        void set(boolean stroke, int color) { pt.setStyle(stroke ? Paint.Style.STROKE : Paint.Style.FILL); pt.setColor(color); invalidate(); }
        @Override protected void onDraw(Canvas cv) {
            if (p == null) return;
            float sc = (Math.min(getWidth(), getHeight()) - 2f * inset) / 24f;
            cv.save();
            cv.translate((getWidth() - 24f * sc) / 2f, (getHeight() - 24f * sc) / 2f);
            cv.scale(sc, sc);
            cv.drawPath(p, pt);
            cv.restore();
        }
    }

    static final class CmtAv extends View {
        private final Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG), tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        private Paint bp; private Bitmap bm; private String ch = "?";
        CmtAv(Context c) {
            super(c);
            bg.setColor(0xFF6B5A50); tp.setColor(Color.WHITE);
            tp.setTypeface(Typeface.DEFAULT_BOLD); tp.setTextAlign(Paint.Align.CENTER);
        }
        void bind(String letter, Bitmap b) {
            ch = letter; bm = b;
            if (b != null) { bp = new Paint(Paint.ANTI_ALIAS_FLAG); bp.setShader(new BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)); } else bp = null;
            invalidate();
        }
        @Override protected void onDraw(Canvas cv) {
            float w = getWidth(), h = getHeight(), r = Math.min(w, h) / 2f;
            cv.drawCircle(w / 2f, h / 2f, r, bg);
            if (bp != null && bm != null) {
                Matrix m = new Matrix();
                float sc = Math.max(w / bm.getWidth(), h / bm.getHeight());
                m.setScale(sc, sc);
                m.postTranslate((w - bm.getWidth() * sc) / 2f, (h - bm.getHeight() * sc) / 2f);
                bp.getShader().setLocalMatrix(m);
                cv.drawCircle(w / 2f, h / 2f, r, bp);
            } else {
                tp.setTextSize(r * 0.9f);
                cv.drawText(ch, w / 2f, h / 2f - (tp.descent() + tp.ascent()) / 2f, tp);
            }
        }
    }

    private void http(final String method, final String path, final JSONObject body, final CB cb) {
        new Thread(() -> {
            JSONObject out = null;
            try {
                java.net.HttpURLConnection h = (java.net.HttpURLConnection) new java.net.URL(api + path).openConnection();
                h.setRequestMethod(method); h.setConnectTimeout(10000); h.setReadTimeout(15000);
                if (token.length() > 0) h.setRequestProperty("X-Session-Token", token);
                if (body != null) {
                    h.setRequestProperty("Content-Type", "application/json");
                    h.setDoOutput(true);
                    h.getOutputStream().write(body.toString().getBytes("UTF-8"));
                }
                int code = h.getResponseCode();
                java.io.InputStream in = code >= 400 ? h.getErrorStream() : h.getInputStream();
                out = new JSONObject(in == null ? "" : new String(readAll(in), "UTF-8"));
            } catch (Throwable t) { out = null; }
            final JSONObject fo = out;
            ui.post(() -> cb.done(fo));
        }).start();
    }
    private static String enc(String s) { try { return java.net.URLEncoder.encode(s, "UTF-8").replace("+", "%20"); } catch (Throwable t) { return s; } }

    private void loadAv(final CmtAv v, final String letter, final String url) {
        v.bind(letter, null);
        if (url == null || url.isEmpty()) return;
        Bitmap cached; synchronized (AV) { cached = AV.get(url); }
        if (cached != null) { v.bind(letter, cached); return; }
        new Thread(() -> {
            try {
                java.net.HttpURLConnection h = (java.net.HttpURLConnection) new java.net.URL(url).openConnection();
                h.setConnectTimeout(8000); h.setReadTimeout(8000);
                byte[] b = readAll(h.getInputStream());
                BitmapFactory.Options o = new BitmapFactory.Options();
                o.inJustDecodeBounds = true;
                BitmapFactory.decodeByteArray(b, 0, b.length, o);
                int ss = 1;
                while (o.outWidth / (ss * 2) >= dp(80)) ss *= 2;
                o = new BitmapFactory.Options();
                o.inSampleSize = ss;
                final Bitmap bm = BitmapFactory.decodeByteArray(b, 0, b.length, o);
                if (bm == null) return;
                synchronized (AV) { AV.put(url, bm); }
                ui.post(() -> v.bind(letter, bm));
            } catch (Throwable t) { }
        }).start();
    }

    void show(String k, String t, String a, JSONArray e) {
        key = k; token = t == null ? "" : t; api = a; emo = e;
        build();
        alive = true;
        loading = true;
        render();
        CmtLog.i("show() enter");
        dlg.show();
        CmtLog.i("dlg.show() returned");
        try { final android.view.View dv = dlg.getWindow().getDecorView(); dv.getViewTreeObserver().addOnDrawListener(new android.view.ViewTreeObserver.OnDrawListener() { int dk = 0; @Override public void onDraw() { if (dk++ < 3) CmtLog.i("dialog draw #" + dk + " h=" + dv.getHeight() + " ty=" + dv.getTranslationY() + " alpha=" + dv.getAlpha()); } }); } catch (Throwable ex) { }
        load(false);
    }

    private void build() {
        final Context c = ctx;
        dlg = new Dialog(c);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);
        FrameLayout rootF = new FrameLayout(c);
        float r = dp(16);
        float[] top = new float[]{r, r, r, r, 0, 0, 0, 0};
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.WHITE); bg.setCornerRadii(top);
        rootF.setBackground(bg);
        rootF.setFocusableInTouchMode(true);
        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        rootF.addView(col, new FrameLayout.LayoutParams(-1, -1));

        FrameLayout head = new FrameLayout(c);
        count = tv("0 comments", 15, 0xFF111111, true);
        count.setGravity(Gravity.CENTER);
        count.setPadding(dp(48), dp(16), dp(48), dp(16));
        head.addView(count, new FrameLayout.LayoutParams(-1, -2));
        TextView x = tv("\u00D7", 26, 0xFF111111, false);
        x.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams xl = new FrameLayout.LayoutParams(dp(40), dp(40), Gravity.TOP | Gravity.END);
        xl.topMargin = dp(6); xl.rightMargin = dp(8);
        x.setOnClickListener(v -> dlg.dismiss());
        head.addView(x, xl);
        col.addView(head, new LinearLayout.LayoutParams(-1, -2));
        col.addView(line(), new LinearLayout.LayoutParams(-1, 1));

        rb = new LinearLayout(c);
        rb.setOrientation(LinearLayout.HORIZONTAL);
        rb.setGravity(Gravity.CENTER_VERTICAL);
        GradientDrawable rbg = new GradientDrawable();
        rbg.setColor(0xFFF1F1F2); rbg.setCornerRadius(dp(12));
        rb.setBackground(rbg);
        rb.setPadding(dp(14), dp(7), dp(14), dp(7));
        rb.setVisibility(View.GONE);
        rbText = tv("", 13, 0xFF555555, false);
        rb.addView(rbText, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView rx = tv("\u00D7", 20, 0xFF555555, false);
        rx.setPadding(dp(4), 0, dp(4), 0);
        rx.setOnClickListener(v -> cancelMode());
        rb.addView(rx, new LinearLayout.LayoutParams(-2, -2));
        LinearLayout.LayoutParams rbl = new LinearLayout.LayoutParams(-1, -2);
        rbl.setMargins(dp(14), dp(8), dp(14), 0);
        col.addView(rb, rbl);

        LinearLayout ir = new LinearLayout(c);
        ir.setOrientation(LinearLayout.HORIZONTAL);
        ir.setGravity(Gravity.CENTER_VERTICAL);
        ir.setPadding(dp(14), dp(12), dp(14), dp(4));
        input = new EditText(c);
        input.setSingleLine(true);
        input.setTextSize(16);
        input.setTextColor(0xFF111111);
        input.setHintTextColor(0xFF555555);
        GradientDrawable ib = new GradientDrawable();
        ib.setColor(Color.WHITE); ib.setCornerRadius(dp(26)); ib.setStroke(Math.max(2, dp(1.5f)), 0xFF111111);
        input.setBackground(ib);
        input.setPadding(dp(18), dp(13), dp(18), dp(13));
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(150)});
        input.setImeOptions(EditorInfo.IME_ACTION_SEND);
        input.setOnEditorActionListener((tv2, id, ev) -> { send(); return true; });
        input.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c2) { }
            public void onTextChanged(CharSequence s, int a, int b, int c2) { syncSend(); }
            public void afterTextChanged(Editable e) { }
        });
        ir.addView(input, new LinearLayout.LayoutParams(0, -2, 1f));
        sendBtn = new CmtIco(c, P_UP, true, 0xFFA8A8A8, 2.6f, dp(11));
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(dp(44), dp(44));
        sl.leftMargin = dp(6);
        sendBtn.setOnClickListener(v -> { if (sendOn) send(); });
        ir.addView(sendBtn, sl);
        col.addView(ir, new LinearLayout.LayoutParams(-1, -2));

        HorizontalScrollView hs = new HorizontalScrollView(c);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout hl = new LinearLayout(c);
        hl.setPadding(dp(10), dp(2), dp(10), dp(8));
        for (int i = 0; i < emo.length(); i++) {
            final String em = emo.optString(i);
            TextView e = tv(em, 22, 0xFF111111, false);
            e.setPadding(dp(7), dp(6), dp(7), dp(6));
            e.setOnClickListener(v -> onEmoji(em));
            hl.addView(e, new LinearLayout.LayoutParams(-2, -2));
        }
        hs.addView(hl, new FrameLayout.LayoutParams(-2, -2));
        col.addView(hs, new LinearLayout.LayoutParams(-1, -2));
        col.addView(line(), new LinearLayout.LayoutParams(-1, 1));

        scroll = new ScrollView(c);
        list = new LinearLayout(c);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(dp(16), dp(6), dp(16), dp(6));
        scroll.addView(list, new FrameLayout.LayoutParams(-1, -2));
        scroll.getViewTreeObserver().addOnScrollChangedListener(() -> {
            View ch = scroll.getChildAt(0);
            if (ch != null && more && !loading && scroll.getScrollY() + scroll.getHeight() > ch.getHeight() - dp(200)) load(true);
        });
        col.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));

        confirm = new FrameLayout(c);
        GradientDrawable cbg = new GradientDrawable();
        cbg.setColor(0x73000000); cbg.setCornerRadii(top);
        confirm.setBackground(cbg);
        confirm.setClickable(true);
        confirm.setVisibility(View.GONE);
        LinearLayout card = new LinearLayout(c);
        card.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable cd = new GradientDrawable();
        cd.setColor(Color.WHITE); cd.setCornerRadius(dp(16));
        card.setBackground(cd);
        card.setPadding(dp(20), dp(20), dp(20), dp(20));
        TextView t1 = tv("Delete comment?", 17, 0xFF111111, true);
        t1.setGravity(Gravity.CENTER);
        card.addView(t1, new LinearLayout.LayoutParams(-1, -2));
        TextView t2 = tv("This can't be undone.", 14, 0xFF666666, false);
        t2.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams t2l = new LinearLayout.LayoutParams(-1, -2);
        t2l.topMargin = dp(6); t2l.bottomMargin = dp(16);
        card.addView(t2, t2l);
        LinearLayout btns = new LinearLayout(c);
        TextView no = cbtn("Cancel", 0xFFEEEEEE, 0xFF111111);
        TextView yes = cbtn("Delete", 0xFFE5322D, Color.WHITE);
        no.setOnClickListener(v -> { delId = null; confirm.setVisibility(View.GONE); });
        yes.setOnClickListener(v -> { String id = delId; delId = null; confirm.setVisibility(View.GONE); doDelete(id); });
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(0, -2, 1f);
        bl.rightMargin = dp(5);
        LinearLayout.LayoutParams bl2 = new LinearLayout.LayoutParams(0, -2, 1f);
        bl2.leftMargin = dp(5);
        btns.addView(no, bl); btns.addView(yes, bl2);
        card.addView(btns, new LinearLayout.LayoutParams(-1, -2));
        confirm.addView(card, new FrameLayout.LayoutParams(dp(290), -2, Gravity.CENTER));
        rootF.addView(confirm, new FrameLayout.LayoutParams(-1, -1));

        dlg.setContentView(rootF);
        dlg.setCanceledOnTouchOutside(true);
        dlg.setOnKeyListener((d, k, e) -> { if (k == android.view.KeyEvent.KEYCODE_BACK) { if (e.getAction() == android.view.KeyEvent.ACTION_UP) dlg.dismiss(); return true; } return false; });
        dlg.setOnDismissListener(d -> { alive = false; CmtLog.i("dialog dismissed"); CmtLog.finish(c); hideKb(); });
        Window w = dlg.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(0));
            w.setGravity(Gravity.BOTTOM);
            w.setWindowAnimations(R.style.CommentsSheetAnim);
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, Math.round(c.getResources().getDisplayMetrics().heightPixels * 0.72f));
            w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            w.setDimAmount(0.5f);
            w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE | WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN);
            try { if (c instanceof Activity) w.getDecorView().setSystemUiVisibility(((Activity) c).getWindow().getDecorView().getSystemUiVisibility()); } catch (Throwable t) { }
        }
    }

    private TextView cbtn(String t, int bgc, int fg) {
        TextView v = tv(t, 15, fg, true);
        v.setGravity(Gravity.CENTER);
        v.setPadding(0, dp(12), 0, dp(12));
        GradientDrawable g = new GradientDrawable();
        g.setColor(bgc); g.setCornerRadius(dp(12));
        v.setBackground(g);
        return v;
    }

    private void showKb() {
        ui.postDelayed(() -> {
            try {
                InputMethodManager imm = (InputMethodManager) ctx.getSystemService(Context.INPUT_METHOD_SERVICE);
                if (imm != null && input != null) imm.showSoftInput(input, 0);
            } catch (Throwable t) { }
        }, 60);
    }
    private void hideKb() {
        try {
            InputMethodManager imm = (InputMethodManager) ctx.getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null && input != null) imm.hideSoftInputFromWindow(input.getWindowToken(), 0);
        } catch (Throwable t) { }
    }
    private void syncSend() {
        if (input == null || sendBtn == null) return;
        boolean on = token.length() > 0 && input.getText().toString().trim().length() > 0;
        sendOn = on;
        sendBtn.set(true, on ? 0xFF000000 : 0xFFA8A8A8);
        sendBtn.setScaleX(on ? 1.1f : 1f);
        sendBtn.setScaleY(on ? 1.1f : 1f);
    }
    private void setCnt() {
        if (!loaded) return;
        host.js("try{window._mpfCmtSet&&window._mpfCmtSet(" + JSONObject.quote(key) + "," + total + ")}catch(e){}");
    }

    private void render() {
        if (list == null || !alive) return;
        list.removeAllViews();
        likeViews.clear();
        if (items.isEmpty()) {
            TextView e = tv(loading ? "Lindako" : "No comments yet. Be the first.", 14, 0xFF888888, false);
            e.setGravity(Gravity.CENTER);
            e.setPadding(0, dp(40), 0, dp(40));
            list.addView(e, new LinearLayout.LayoutParams(-1, -2));
        } else {
            for (JSONObject it : items) list.addView(row(it, false), new LinearLayout.LayoutParams(-1, -2));
        }
        count.setText(total + (total == 1 ? " comment" : " comments"));
        setCnt();
        boolean has = token.length() > 0;
        input.setEnabled(has);
        input.setAlpha(has ? 1f : 0.5f);
        input.setHint(!has ? "Sign in to comment" : editId != null ? "Edit your comment..." : replyId != null ? "Reply to " + replyName + "..." : "Add a comment...");
        syncSend();
    }

    private TextView vr(String label, final Runnable go) {
        TextView t = tv(label, 13, 0xFF888888, true);
        t.setPadding(0, dp(6), 0, dp(4));
        t.setOnClickListener(v -> go.run());
        return t;
    }

    private View row(final JSONObject it, boolean rep) {
        final Context c = ctx;
        final String id = s(it, "id");
        LinearLayout r = new LinearLayout(c);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setPadding(0, dp(10), 0, dp(10));
        String nm0 = s(it, "name");
        final String nm = nm0.isEmpty() ? "?" : nm0;
        CmtAv av = new CmtAv(c);
        int sz = dp(rep ? 26 : 38);
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(sz, sz);
        alp.rightMargin = dp(12);
        loadAv(av, nm.substring(0, Character.charCount(nm.codePointAt(0))).toUpperCase(), s(it, "avatarUrl"));
        if (nm.startsWith("@")) av.setOnClickListener(v -> openProf(nm));
        r.addView(av, alp);

        LinearLayout b = new LinearLayout(c);
        b.setOrientation(LinearLayout.VERTICAL);
        r.addView(b, new LinearLayout.LayoutParams(0, -2, 1f));
        b.addView(tv(nm, 13, 0xFF777777, true), new LinearLayout.LayoutParams(-2, -2));
        String rt = s(it, "replyTo"), tx = s(it, "text");
        SpannableString sp = new SpannableString(rt.isEmpty() ? tx : rt + " " + tx);
        if (!rt.isEmpty()) sp.setSpan(new ForegroundColorSpan(0xFF2B5FD9), 0, rt.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        TextView t = tv("", 15, 0xFF111111, false);
        t.setText(sp);
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(-2, -2);
        tl.topMargin = dp(2);
        b.addView(t, tl);

        LinearLayout m = new LinearLayout(c);
        m.setOrientation(LinearLayout.HORIZONTAL);
        m.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams ml = new LinearLayout.LayoutParams(-1, -2);
        ml.topMargin = dp(4);
        b.addView(m, ml);
        LinearLayout.LayoutParams gap = new LinearLayout.LayoutParams(-2, -2);
        gap.rightMargin = dp(14);
        m.addView(tv(ago(s(it, "at")), 13, 0xFF888888, false), gap);
        if (!s(it, "editedAt").isEmpty()) m.addView(tv("edited", 13, 0xFF888888, false), gap);
        TextView rp = tv("Reply", 13, 0xFF888888, true);
        rp.setPadding(0, dp(4), 0, dp(4));
        rp.setOnClickListener(v -> startReply(id));
        m.addView(rp, new LinearLayout.LayoutParams(-2, -2));
        if (truthy(it, "mine")) {
            m.addView(new View(c), new LinearLayout.LayoutParams(0, 1, 1f));
            CmtIco ed = new CmtIco(c, P_EDIT, false, 0xFF888888, 0f, dp(2));
            ed.setOnClickListener(v -> startEdit(id));
            m.addView(ed, new LinearLayout.LayoutParams(dp(22), dp(22)));
            CmtIco dl = new CmtIco(c, P_DEL, false, 0xFF888888, 0f, dp(2));
            dl.setOnClickListener(v -> { delId = id; confirm.setVisibility(View.VISIBLE); });
            LinearLayout.LayoutParams dll = new LinearLayout.LayoutParams(dp(22), dp(22));
            dll.leftMargin = dp(10);
            m.addView(dl, dll);
        }

        int rc = it.optInt("replies");
        if (!rep && rc > 0) {
            final ArrayList<JSONObject> arr = reps.get(id) == null ? new ArrayList<JSONObject>() : reps.get(id);
            if (!opened.contains(id)) {
                b.addView(vr("View " + rc + (rc == 1 ? " reply" : " replies"), () -> {
                    if (reps.get(id) != null) { opened.add(id); render(); } else loadReplies(id, null);
                }));
            } else {
                for (JSONObject x : arr) b.addView(row(x, true), new LinearLayout.LayoutParams(-1, -2));
                if (arr.size() < rc) b.addView(vr("View more replies", () -> loadReplies(id, arr.isEmpty() ? null : arr.get(arr.size() - 1).opt("id"))));
                b.addView(vr("Show less", () -> { opened.remove(id); render(); }));
            }
        }

        LinearLayout lk = new LinearLayout(c);
        lk.setOrientation(LinearLayout.VERTICAL);
        lk.setGravity(Gravity.CENTER_HORIZONTAL);
        lk.setPadding(dp(4), dp(2), dp(4), dp(2));
        fillLike(lk, it);
        lk.setOnClickListener(v -> toggleLike(id));
        likeViews.put(id, lk);
        r.addView(lk, new LinearLayout.LayoutParams(-2, -2));
        return r;
    }

    private void fillLike(LinearLayout lk, JSONObject it) {
        lk.removeAllViews();
        boolean on = truthy(it, "liked");
        int n = it.optInt("likes");
        CmtIco h = on ? new CmtIco(ctx, HP, false, 0xFFFE2C55, 0f, 0) : new CmtIco(ctx, HP, true, 0xFF888888, 1.8f, 0);
        lk.addView(h, new LinearLayout.LayoutParams(dp(22), dp(22)));
        TextView t = tv(n > 0 ? fmtN(n) : "", 12, 0xFF888888, false);
        t.setMinLines(1);
        lk.addView(t, new LinearLayout.LayoutParams(-2, -2));
    }

    private JSONObject find(String id) {
        for (JSONObject o : items) if (s(o, "id").equals(id)) return o;
        for (ArrayList<JSONObject> a : reps.values()) for (JSONObject o : a) if (s(o, "id").equals(id)) return o;
        return null;
    }
    private void openProf(String h) {
        String u = h.startsWith("@") ? h.substring(1) : h;
        if (u.isEmpty()) return;
        host.js("try{if(typeof window.openCreatorPage==='function')window.openCreatorPage(" + JSONObject.quote(u) + ")}catch(e){}");
        dlg.dismiss();
    }
    private ArrayList<JSONObject> toList(JSONArray a) {
        ArrayList<JSONObject> l = new ArrayList<>();
        if (a != null) for (int i = 0; i < a.length(); i++) { JSONObject o = a.optJSONObject(i); if (o != null) l.add(o); }
        return l;
    }

    private void load(final boolean append) {
        loading = true;
        String before = (append && !items.isEmpty()) ? s(items.get(items.size() - 1), "id") : "";
        http("GET", "/studio/comments/" + enc(key) + (before.isEmpty() ? "" : "?before=" + enc(before)), null, j -> {
            loading = false;
            if (!alive) return;
            if (j == null || !truthy(j, "ok")) { render(); return; }
            ArrayList<JSONObject> got = toList(j.optJSONArray("items"));
            if (!append) items.clear();
            items.addAll(got);
            total = j.optInt("total"); more = truthy(j, "more"); loaded = true;
            render();
        });
    }

    private void loadReplies(final String pid, final Object after) {
        http("GET", "/studio/replies/" + enc(pid) + (after == null ? "" : "?after=" + enc(String.valueOf(after))), null, j -> {
            if (!alive) return;
            if (j == null || !truthy(j, "ok")) { render(); return; }
            ArrayList<JSONObject> got = toList(j.optJSONArray("items"));
            ArrayList<JSONObject> cur = reps.get(pid);
            if (after != null && cur != null) {
                HashSet<String> seen = new HashSet<>();
                for (JSONObject x : cur) seen.add(s(x, "id"));
                for (JSONObject x : got) if (!seen.contains(s(x, "id"))) cur.add(x);
            } else reps.put(pid, got);
            opened.add(pid);
            render();
        });
    }

    private void toggleLike(final String id) {
        if (token.isEmpty()) { toast("Sign in to like comments"); return; }
        final JSONObject it = find(id);
        if (it == null) return;
        final boolean want = !truthy(it, "liked");
        put(it, "liked", want);
        put(it, "likes", Math.max(0, it.optInt("likes") + (want ? 1 : -1)));
        paintLike(id, it);
        http("POST", "/studio/comment/like", jo("id", it.opt("id"), "like", want), j -> {
            if (j != null && truthy(j, "ok")) {
                put(it, "liked", truthy(j, "liked")); put(it, "likes", j.optInt("likes"));
            } else {
                put(it, "liked", !want);
                put(it, "likes", Math.max(0, it.optInt("likes") + (want ? -1 : 1)));
            }
            if (alive) paintLike(id, it);
        });
    }
    private void paintLike(String id, JSONObject it) { LinearLayout lk = likeViews.get(id); if (lk != null) fillLike(lk, it); }

    private void startReply(String id) {
        if (token.isEmpty()) { toast("Sign in to reply"); return; }
        JSONObject it = find(id);
        if (it == null) return;
        replyId = id; replyName = s(it, "name").isEmpty() ? "?" : s(it, "name"); editId = null;
        input.setText("");
        bar();
    }
    private void startEdit(String id) {
        JSONObject it = find(id);
        if (it == null || !truthy(it, "mine")) return;
        editId = id; replyId = null;
        input.setText(s(it, "text"));
        input.setSelection(input.getText().length());
        bar();
    }
    private void cancelMode() {
        if (editId != null) input.setText("");
        editId = null; replyId = null;
        bar();
    }
    private void bar() {
        if (editId != null) { rb.setVisibility(View.VISIBLE); rbText.setText("Editing your comment"); }
        else if (replyId != null) { rb.setVisibility(View.VISIBLE); rbText.setText("Replying to " + replyName); }
        else rb.setVisibility(View.GONE);
        render();
        if (editId != null || replyId != null) { input.requestFocus(); showKb(); }
    }

    private void onEmoji(String em) {
        if (token.isEmpty()) { toast("Sign in to comment"); return; }
        String cur = input.getText().toString();
        int a = input.getSelectionStart(), b = input.getSelectionEnd();
        if (a < 0 || b < 0) { a = cur.length(); b = a; }
        if (a > b) { int t = a; a = b; b = t; }
        String nv = cur.substring(0, a) + em + cur.substring(b);
        if (nv.length() > 150) return;
        input.setText(nv);
        input.setSelection(a + em.length());
        host.js("try{window._mpfCmtBump&&window._mpfCmtBump(" + JSONObject.quote(em) + ")}catch(e){}");
        input.requestFocus();
        showKb();
        syncSend();
    }

    private void send() {
        String v = input.getText().toString().replaceAll("\\s+", " ").trim();
        if (v.isEmpty() || busy) return;
        if (token.isEmpty()) { toast("Sign in to comment"); return; }
        busy = true;
        final String ed = editId, rpId = replyId, vv = v;
        String path; JSONObject body;
        if (ed != null) {
            JSONObject t = find(ed);
            path = "/studio/comment/edit"; body = jo("id", t == null ? ed : t.opt("id"), "text", v);
        } else {
            path = "/studio/comment"; body = jo("key", key, "text", v);
            if (rpId != null) { JSONObject t = find(rpId); put(body, "parentId", t == null ? rpId : t.opt("id")); }
        }
        http("POST", path, body, j -> {
            busy = false;
            if (!alive) return;
            if (j == null) { toast("Network error"); return; }
            if (!truthy(j, "ok")) { toast(s(j, "error").isEmpty() ? "Could not post comment" : s(j, "error")); return; }
            if (ed != null) {
                JSONObject it = find(ed);
                if (it != null) { put(it, "text", s(j, "text").isEmpty() ? vv : s(j, "text")); put(it, "editedAt", s(j, "editedAt").isEmpty() ? nowIso() : s(j, "editedAt")); }
                input.setText(""); editId = null; bar(); return;
            }
            input.setText(""); total++;
            JSONObject item = j.optJSONObject("item");
            String pid = s(j, "parent");
            if (!pid.isEmpty()) {
                JSONObject par = find(pid);
                if (par != null) put(par, "replies", par.optInt("replies") + 1);
                ArrayList<JSONObject> a = reps.get(pid);
                if (a != null && item != null) { a.add(0, item); opened.add(pid); } else loadReplies(pid, null);
            } else if (item != null) {
                items.add(0, item);
                scroll.scrollTo(0, 0);
            }
            replyId = null;
            bar();
        });
    }

    private void doDelete(final String id) {
        if (id == null) return;
        JSONObject t = find(id);
        http("POST", "/studio/comment/delete", jo("id", t == null ? id : t.opt("id")), j -> {
            if (!alive) return;
            if (j == null) { toast("Network error"); return; }
            if (!truthy(j, "ok")) { toast(s(j, "error").isEmpty() ? "Could not delete" : s(j, "error")); return; }
            int gone = j.optInt("removed", 1); if (gone <= 0) gone = 1;
            boolean hit = false;
            for (int i = 0; i < items.size(); i++) if (s(items.get(i), "id").equals(id)) { items.remove(i); hit = true; break; }
            if (hit) { reps.remove(id); opened.remove(id); }
            else {
                for (java.util.Map.Entry<String, ArrayList<JSONObject>> en : reps.entrySet()) {
                    ArrayList<JSONObject> a = en.getValue();
                    for (int i = 0; i < a.size(); i++) if (s(a.get(i), "id").equals(id)) {
                        a.remove(i);
                        JSONObject par = find(en.getKey());
                        if (par != null) put(par, "replies", Math.max(0, par.optInt("replies") - 1));
                        break;
                    }
                }
            }
            total = Math.max(0, total - gone);
            if (id.equals(editId) || id.equals(replyId)) { editId = null; replyId = null; input.setText(""); bar(); } else render();
        });
    }
}
