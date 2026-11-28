package com.arpanjot.punjabinews;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/** Tiny HTTP helper. */
final class Http {
    private Http() {}

    static final String UA = "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120 Mobile Safari/537.36";

    private static HttpURLConnection open(String url, int hops) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(10000);
        c.setReadTimeout(15000);
        c.setInstanceFollowRedirects(true);
        c.setRequestProperty("User-Agent", UA);
        c.setRequestProperty("Accept-Language", "pa-IN,pa;q=0.9,en;q=0.5");
        int code = c.getResponseCode();
        if (code >= 300 && code < 400 && hops < 4) { // cross-protocol redirect
            String loc = c.getHeaderField("Location");
            c.disconnect();
            if (loc != null) return open(new URL(new URL(url), loc).toString(), hops + 1);
        }
        if (code >= 400) { c.disconnect(); throw new IOException("HTTP " + code); }
        return c;
    }

    static String text(String url, int maxChars) throws IOException {
        HttpURLConnection c = open(url, 0);
        try (Reader r = new InputStreamReader(c.getInputStream(), StandardCharsets.UTF_8)) {
            StringBuilder sb = new StringBuilder(64 * 1024);
            char[] buf = new char[16 * 1024];
            int n;
            while ((n = r.read(buf)) > 0) {
                sb.append(buf, 0, n);
                if (sb.length() >= maxChars) break;
            }
            return sb.toString();
        } finally {
            c.disconnect();
        }
    }

    /** POSTs a form (application/x-www-form-urlencoded) and returns the reply as text. */
    static String postForm(String url, String form, int maxChars) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(10000);
        c.setReadTimeout(15000);
        c.setRequestMethod("POST");
        c.setDoOutput(true);
        c.setRequestProperty("User-Agent", UA);
        c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded;charset=UTF-8");
        try {
            c.getOutputStream().write(form.getBytes(StandardCharsets.UTF_8));
            int code = c.getResponseCode();
            if (code >= 400) throw new IOException("HTTP " + code);
            try (Reader r = new InputStreamReader(c.getInputStream(), StandardCharsets.UTF_8)) {
                StringBuilder sb = new StringBuilder();
                char[] buf = new char[8192];
                int n;
                while ((n = r.read(buf)) > 0 && sb.length() < maxChars) sb.append(buf, 0, n);
                return sb.toString();
            }
        } finally {
            c.disconnect();
        }
    }

    static byte[] bytes(String url, int max) throws IOException {
        HttpURLConnection c = open(url, 0);
        try (InputStream in = c.getInputStream()) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[16 * 1024];
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
                if (out.size() > max) throw new IOException("too large");
            }
            return out.toByteArray();
        } finally {
            c.disconnect();
        }
    }
}
