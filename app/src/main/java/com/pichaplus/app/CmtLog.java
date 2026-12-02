package com.pichaplus.app;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

final class CmtLog {
    private static final StringBuilder sb = new StringBuilder();
    private static final Handler H = new Handler(Looper.getMainLooper());
    private static long t0 = 0;
    private static volatile boolean active = false;

    static synchronized void start() {
        sb.setLength(0);
        t0 = SystemClock.elapsedRealtime();
        active = true;
    }

    static synchronized void i(String m) {
        if (!active) return;
        sb.append(SystemClock.elapsedRealtime() - t0).append("ms ").append(m).append('\n');
        android.util.Log.d("CmtLog", m);
    }

    static void sample(final View v) { sample(v, 1500); }

    static void sample(final View v, final long ms) {
        final String[] last = {""};
        final long end = SystemClock.elapsedRealtime() + ms;
        H.post(new Runnable() {
            @Override public void run() {
                if (!active) return;
                String sig;
                try {
                    ViewGroup.LayoutParams lp = v.getLayoutParams();
                    sig = "vis=" + v.getVisibility() + " alpha=" + v.getAlpha() + " size=" + v.getWidth() + "x" + v.getHeight()
                        + " lp=" + (lp == null ? "null" : lp.width + "x" + lp.height) + " clip=" + v.getClipBounds();
                } catch (Throwable t) { sig = "err " + t; }
                if (!sig.equals(last[0])) { last[0] = sig; i("PAGER " + sig); }
                if (SystemClock.elapsedRealtime() < end) H.postDelayed(this, 40);
            }
        });
    }

    static void openWatch(final Context c, final View v) {
        start();
        i("web called PichaShorts.open()");
        sample(v, 3500);
        H.postDelayed(new Runnable() { @Override public void run() { finish(c); } }, 2400);
    }

    static void finish(final Context c) {
        H.postDelayed(new Runnable() {
            @Override public void run() {
                String out;
                synchronized (CmtLog.class) { out = sb.toString(); }
                active = false;
                try {
                    ClipboardManager cm = (ClipboardManager) c.getSystemService(Context.CLIPBOARD_SERVICE);
                    cm.setPrimaryClip(ClipData.newPlainText("cmtlog", out));
                    Toast.makeText(c, "Comments log copied", Toast.LENGTH_SHORT).show();
                } catch (Throwable t) { }
            }
        }, 1200);
    }
}
