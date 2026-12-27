package com.kafi.tvplayer;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;

import javax.net.ssl.SSLSocketFactory;

public class Http {
    private static final int MAX_REDIRECTS = 5;

    public static String get(String urlStr) throws Exception {
        return get(urlStr, 0);
    }

    private static String get(String urlStr, int redirects) throws Exception {
        URL url = new URL(urlStr);
        boolean https = "https".equalsIgnoreCase(url.getProtocol());
        String host = url.getHost();
        int port = url.getPort() > 0 ? url.getPort() : (https ? 443 : 80);
        String path = url.getFile();
        if (path == null || path.isEmpty()) path = "/";

        Socket sock = connect(host, port);
        try {
            if (https) {
                sock = Tls.get().createSocket(sock, host, port, true);
                ((javax.net.ssl.SSLSocket) sock).startHandshake();
            }
            OutputStream out = sock.getOutputStream();
            String req = "GET " + path + " HTTP/1.1\r\n"
                    + "Host: " + host + (url.getPort() > 0 ? ":" + url.getPort() : "") + "\r\n"
                    + "User-Agent: Mozilla/5.0 (Linux; Android) TVPlayer\r\n"
                    + "Accept: */*\r\n"
                    + "Accept-Encoding: identity\r\n"
                    + "Connection: close\r\n\r\n";
            out.write(req.getBytes("US-ASCII"));
            out.flush();

            InputStream in = new BufferedInputStream(sock.getInputStream());
            String statusLine = readLine(in);
            if (statusLine == null) throw new IOException("Empty response");
            String[] parts = statusLine.split(" ");
            int code = parts.length >= 2 ? Integer.parseInt(parts[1].trim()) : 0;
            int contentLength = -1;
            boolean chunked = false;
            String location = null;
            String line;
            while ((line = readLine(in)) != null && !line.isEmpty()) {
                int c = line.indexOf(':');
                if (c < 0) continue;
                String name = line.substring(0, c).trim().toLowerCase();
                String val = line.substring(c + 1).trim();
                if (name.equals("content-length")) {
                    try {
                        contentLength = Integer.parseInt(val);
                    } catch (Exception ignored) {
                    }
                } else if (name.equals("transfer-encoding") && val.toLowerCase().contains("chunked")) {
                    chunked = true;
                } else if (name.equals("location")) {
                    location = val;
                }
            }
            if (code >= 300 && code < 400 && location != null && redirects < MAX_REDIRECTS) {
                String next = new URL(url, location).toString();
                sock.close();
                sock = null;
                return get(next, redirects + 1);
            }
            if (code >= 400) throw new Exception("HTTP " + code);
            byte[] body;
            if (chunked) {
                body = readChunked(in);
            } else if (contentLength >= 0) {
                body = readFixed(in, contentLength);
            } else {
                body = readAll(in);
            }
            return new String(body, "UTF-8");
        } finally {
            if (sock != null) {
                try {
                    sock.close();
                } catch (IOException ignored) {
                }
            }
        }
    }

    private static Socket connect(String host, int port) throws IOException {
        InetAddress[] all = InetAddress.getAllByName(host);
        List<InetAddress> order = new ArrayList<>();
        for (InetAddress a : all) if (a instanceof Inet4Address) order.add(a);
        for (InetAddress a : all) if (!(a instanceof Inet4Address)) order.add(a);
        IOException last = null;
        for (InetAddress a : order) {
            Socket s = new Socket();
            try {
                s.connect(new InetSocketAddress(a, port), 15000);
                s.setSoTimeout(30000);
                return s;
            } catch (IOException e) {
                last = e;
                try {
                    s.close();
                } catch (IOException ignored) {
                }
            }
        }
        throw last != null ? last : new IOException("Cannot resolve " + host);
    }

    private static String readLine(InputStream in) throws IOException {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        int c;
        while ((c = in.read()) != -1) {
            if (c == '\n') break;
            if (c != '\r') b.write(c);
        }
        if (c == -1 && b.size() == 0) return null;
        return new String(b.toByteArray(), "UTF-8");
    }

    private static byte[] readFixed(InputStream in, int len) throws IOException {
        byte[] out = new byte[len];
        int off = 0;
        while (off < len) {
            int r = in.read(out, off, len - off);
            if (r < 0) break;
            off += r;
        }
        if (off == len) return out;
        byte[] cut = new byte[off];
        System.arraycopy(out, 0, cut, 0, off);
        return cut;
    }

    private static byte[] readAll(InputStream in) throws IOException {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int r;
        while ((r = in.read(buf)) != -1) b.write(buf, 0, r);
        return b.toByteArray();
    }

    private static byte[] readChunked(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        while (true) {
            String sizeLine = readLine(in);
            if (sizeLine == null) break;
            int semi = sizeLine.indexOf(';');
            if (semi >= 0) sizeLine = sizeLine.substring(0, semi);
            sizeLine = sizeLine.trim();
            if (sizeLine.isEmpty()) continue;
            int size;
            try {
                size = Integer.parseInt(sizeLine, 16);
            } catch (Exception e) {
                break;
            }
            if (size == 0) break;
            out.write(readFixed(in, size));
            readLine(in);
        }
        return out.toByteArray();
    }
}
