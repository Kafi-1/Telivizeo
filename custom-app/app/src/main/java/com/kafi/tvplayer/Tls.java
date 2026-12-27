package com.kafi.tvplayer;

import java.io.IOException;
import java.net.InetAddress;
import java.net.Socket;
import java.security.KeyStore;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;
import javax.net.ssl.TrustManager;
import javax.net.ssl.TrustManagerFactory;
import javax.net.ssl.X509TrustManager;

public class Tls {
    private static SSLSocketFactory instance;
    private static X509TrustManager trust;

    public static synchronized SSLSocketFactory get() {
        if (instance == null) {
            SSLSocketFactory base;
            try {
                SSLContext ctx = SSLContext.getInstance("TLS");
                ctx.init(null, new TrustManager[]{trustManager()}, null);
                base = ctx.getSocketFactory();
            } catch (Throwable e) {
                App.logError("Tls", "SSLContext setup failed", e);
                base = (SSLSocketFactory) SSLSocketFactory.getDefault();
            }
            instance = new TlsFactory(base);
        }
        return instance;
    }

    public static void configure(SSLSocket s) {
        try {
            List<String> supported = Arrays.asList(s.getSupportedProtocols());
            List<String> protos = new ArrayList<>();
            for (String p : new String[]{"TLSv1.3", "TLSv1.2"}) {
                if (supported.contains(p)) protos.add(p);
            }
            if (!protos.isEmpty()) {
                s.setEnabledProtocols(protos.toArray(new String[protos.size()]));
            }
        } catch (Throwable ignored) {
        }
        try {
            List<String> ciphers = new ArrayList<>();
            for (String c : s.getSupportedCipherSuites()) {
                String u = c.toUpperCase();
                if (u.contains("RC4") || u.contains("DES") || u.contains("EXPORT")
                        || u.contains("NULL") || u.contains("MD5") || u.contains("ANON")) continue;
                ciphers.add(c);
            }
            if (!ciphers.isEmpty()) {
                s.setEnabledCipherSuites(ciphers.toArray(new String[ciphers.size()]));
            }
        } catch (Throwable ignored) {
        }
    }

    public static synchronized X509TrustManager trustManager() {
        if (trust == null) {
            try {
                TrustManagerFactory tmf = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
                tmf.init((KeyStore) null);
                for (TrustManager tm : tmf.getTrustManagers()) {
                    if (tm instanceof X509TrustManager) {
                        trust = (X509TrustManager) tm;
                        break;
                    }
                }
            } catch (Throwable e) {
                App.logError("Tls", "System TrustManager failed", e);
            }
            if (trust == null) {
                trust = new X509TrustManager() {
                    public void checkClientTrusted(X509Certificate[] chain, String authType) throws java.security.cert.CertificateException {
                        throw new java.security.cert.CertificateException("No trust manager");
                    }

                    public void checkServerTrusted(X509Certificate[] chain, String authType) throws java.security.cert.CertificateException {
                        throw new java.security.cert.CertificateException("No trust manager");
                    }

                    public X509Certificate[] getAcceptedIssuers() {
                        return new X509Certificate[0];
                    }
                };
            }
        }
        return trust;
    }

    private static class TlsFactory extends SSLSocketFactory {
        private final SSLSocketFactory d;

        TlsFactory(SSLSocketFactory d) {
            this.d = d;
        }

        private Socket wrap(Socket s) {
            if (s instanceof SSLSocket) configure((SSLSocket) s);
            return s;
        }

        @Override
        public String[] getDefaultCipherSuites() {
            return d.getDefaultCipherSuites();
        }

        @Override
        public String[] getSupportedCipherSuites() {
            return d.getSupportedCipherSuites();
        }

        @Override
        public Socket createSocket() throws IOException {
            return wrap(d.createSocket());
        }

        @Override
        public Socket createSocket(Socket s, String host, int port, boolean autoClose) throws IOException {
            return wrap(d.createSocket(s, host, port, autoClose));
        }

        @Override
        public Socket createSocket(String host, int port) throws IOException {
            return wrap(d.createSocket(host, port));
        }

        @Override
        public Socket createSocket(String host, int port, InetAddress localHost, int localPort) throws IOException {
            return wrap(d.createSocket(host, port, localHost, localPort));
        }

        @Override
        public Socket createSocket(InetAddress host, int port) throws IOException {
            return wrap(d.createSocket(host, port));
        }

        @Override
        public Socket createSocket(InetAddress address, int port, InetAddress localAddress, int localPort) throws IOException {
            return wrap(d.createSocket(address, port, localAddress, localPort));
        }
    }
}
