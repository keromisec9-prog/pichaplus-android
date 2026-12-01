package com.pichaplus.app;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class CastRelay {
    private final ExecutorService pool = Executors.newCachedThreadPool();
    private final Set<Socket> open = Collections.synchronizedSet(new HashSet<Socket>());
    private ServerSocket server;
    private volatile String base = "", real = "", path = "";
    private volatile long total = -1;
    private int gen = 0;

    synchronized String urlFor(String realUrl) throws IOException {
        if (server == null || server.isClosed()) {
            final ServerSocket ss = new ServerSocket(0, 16);
            server = ss;
            pool.execute(() -> {
                while (!ss.isClosed()) {
                    try { final Socket sk = ss.accept(); open.add(sk); pool.execute(() -> serve(sk)); }
                    catch (IOException e) { break; }
                }
            });
        }
        String ip = localIp();
        if (ip == null) throw new IOException("no lan ip");
        closeAll();
        base = "http://" + ip + ":" + server.getLocalPort();
        real = realUrl; total = -1; path = "/s" + (++gen) + "/video.mp4";
        return base + path;
    }

    synchronized void stop() {
        closeAll();
        try { if (server != null) server.close(); } catch (IOException e) { }
        server = null; real = ""; path = ""; base = ""; total = -1;
    }

    String resolve(String u) {
        String b = base, r = real;
        return (u != null && !b.isEmpty() && !r.isEmpty() && u.startsWith(b + "/")) ? r : u;
    }

    private void closeAll() {
        for (Socket sk : new ArrayList<Socket>(open)) { try { sk.close(); } catch (IOException e) { } }
        open.clear();
    }

    private static String localIp() {
        try {
            String best = null;
            for (NetworkInterface ni : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!ni.isUp() || ni.isLoopback()) continue;
                for (InetAddress a : Collections.list(ni.getInetAddresses())) {
                    if (a instanceof Inet4Address && a.isSiteLocalAddress()) {
                        String n = ni.getName();
                        if (n.startsWith("wlan") || n.startsWith("ap")) return a.getHostAddress();
                        if (best == null) best = a.getHostAddress();
                    }
                }
            }
            return best;
        } catch (Exception e) { return null; }
    }

    private static HttpURLConnection openUp(String url, long from, long to) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(8000);
        c.setReadTimeout(20000);
        c.setRequestProperty("Range", "bytes=" + from + "-" + to);
        c.setRequestProperty("Accept-Encoding", "identity");
        int code = c.getResponseCode();
        if (code == 206 || (code == 200 && from == 0)) return c;
        c.disconnect();
        throw new IOException("HTTP " + code);
    }

    private static boolean fatal(IOException ex) {
        String m = ex.getMessage();
        return m != null && m.startsWith("HTTP 4") && !m.startsWith("HTTP 429") && !m.startsWith("HTTP 408");
    }

    private static void quiet(HttpURLConnection c) { if (c != null) { try { c.disconnect(); } catch (Throwable t) { } } }

    private long ensureTotal(String url) {
        if (total > 0) return total;
        HttpURLConnection c = null;
        try {
            c = openUp(url, 0, 0);
            String cr = c.getHeaderField("Content-Range");
            long t = -1;
            if (cr != null && cr.lastIndexOf('/') >= 0) t = Long.parseLong(cr.substring(cr.lastIndexOf('/') + 1).trim());
            if (t > 0 && url.equals(real)) total = t;
            return t;
        } catch (Exception e) { return -1; } finally { quiet(c); }
    }

    private static String readHead(InputStream in) throws IOException {
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        int m = 0, x;
        while ((x = in.read()) != -1) {
            bo.write(x);
            if (bo.size() > 16384) return null;
            if (x == '\r' && (m == 0 || m == 2)) m++;
            else if (x == '\n' && (m == 1 || m == 3)) m++;
            else m = (x == '\r') ? 1 : 0;
            if (m == 4) return bo.toString("UTF-8");
        }
        return null;
    }

    private static void reply(OutputStream out, String status, String extra) throws IOException {
        out.write(("HTTP/1.1 " + status + "\r\n" + (extra == null ? "" : extra) + "Content-Length: 0\r\nConnection: close\r\n\r\n").getBytes("UTF-8"));
        out.flush();
    }

    private void serve(Socket s) {
        HttpURLConnection c = null;
        try {
            s.setSoTimeout(15000);
            s.setTcpNoDelay(true);
            InputStream in = s.getInputStream();
            OutputStream out = s.getOutputStream();
            String head = readHead(in);
            if (head == null) return;
            s.setSoTimeout(0);
            String[] lines = head.split("\r\n");
            String[] rl = lines[0].split(" ");
            if (rl.length < 2) return;
            String method = rl[0].toUpperCase(Locale.US);
            String p = rl[1];
            int qi = p.indexOf('?');
            if (qi >= 0) p = p.substring(0, qi);
            boolean part = false, suffix = false;
            long ra = 0, rb = -1;
            for (int i = 1; i < lines.length; i++) {
                if (lines[i].toLowerCase(Locale.US).startsWith("range:")) {
                    Matcher m = Pattern.compile("bytes\\s*=\\s*(\\d*)\\s*-\\s*(\\d*)").matcher(lines[i]);
                    if (m.find()) {
                        part = true;
                        if (m.group(1).isEmpty()) { suffix = true; ra = m.group(2).isEmpty() ? 0 : Long.parseLong(m.group(2)); }
                        else { ra = Long.parseLong(m.group(1)); rb = m.group(2).isEmpty() ? -1 : Long.parseLong(m.group(2)); }
                    }
                }
            }
            final String url = real;
            if (url.isEmpty() || !p.equals(path)) { reply(out, "404 Not Found", null); return; }
            long len = ensureTotal(url);
            if (len <= 0) { reply(out, "502 Bad Gateway", null); return; }
            long start = suffix ? Math.max(0, len - ra) : ra;
            long end = suffix ? len - 1 : ((rb < 0 || rb >= len) ? len - 1 : rb);
            if (start >= len || end < start) { reply(out, "416 Range Not Satisfiable", "Content-Range: bytes */" + len + "\r\n"); return; }
            StringBuilder h = new StringBuilder(part ? "HTTP/1.1 206 Partial Content\r\n" : "HTTP/1.1 200 OK\r\n");
            if (part) h.append("Content-Range: bytes ").append(start).append('-').append(end).append('/').append(len).append("\r\n");
            h.append("Content-Type: video/mp4\r\nAccept-Ranges: bytes\r\nContent-Length: ").append(end - start + 1).append("\r\nConnection: close\r\n\r\n");
            out.write(h.toString().getBytes("UTF-8"));
            out.flush();
            if (method.equals("HEAD")) return;
            long pos = start;
            int fails = 0;
            InputStream up = null;
            byte[] buf = new byte[65536];
            while (pos <= end) {
                if (up == null) {
                    try { c = openUp(url, pos, end); up = c.getInputStream(); }
                    catch (IOException ex) {
                        quiet(c); c = null; up = null;
                        if (fatal(ex) || ++fails > 8) return;
                        Thread.sleep(Math.min(4000L, 500L * fails));
                        continue;
                    }
                }
                int r;
                try { r = up.read(buf, 0, (int) Math.min((long) buf.length, end - pos + 1)); } catch (IOException ex) { r = -1; }
                if (r <= 0) {
                    quiet(c); c = null; up = null;
                    if (++fails > 8) return;
                    Thread.sleep(Math.min(4000L, 500L * fails));
                    continue;
                }
                out.write(buf, 0, r);
                pos += r;
                fails = 0;
            }
            out.flush();
        } catch (Throwable t) {
        } finally {
            quiet(c);
            try { s.close(); } catch (IOException e) { }
            open.remove(s);
        }
    }
}
