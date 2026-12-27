package com.kafi.tvplayer;

import android.content.Context;

import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.Socket;
import java.security.KeyStore;
import java.security.cert.Certificate;
import java.security.cert.CertificateException;
import java.security.cert.CertificateFactory;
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
            SSLSocketFactory base = null;
            try {
                SSLContext ctx = SSLContext.getInstance("TLS", org.conscrypt.Conscrypt.newProvider());
                ctx.init(null, new TrustManager[]{trustManager()}, null);
                base = ctx.getSocketFactory();
            } catch (Throwable e) {
                App.logError("Tls", "Conscrypt SSLContext failed", e);
            }
            if (base == null) {
                try {
                    SSLContext ctx = SSLContext.getInstance("TLS");
                    ctx.init(null, new TrustManager[]{trustManager()}, null);
                    base = ctx.getSocketFactory();
                } catch (Throwable e) {
                    App.logError("Tls", "System SSLContext failed", e);
                    base = (SSLSocketFactory) SSLSocketFactory.getDefault();
                }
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
            X509TrustManager system = null;
            try {
                TrustManagerFactory tmf = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
                tmf.init((KeyStore) null);
                system = firstX509(tmf.getTrustManagers());
            } catch (Throwable e) {
                App.logError("Tls", "System TrustManager failed", e);
            }
            X509TrustManager extra = null;
            try {
                Context ctx = App.getAppContext();
                if (ctx != null) {
                    KeyStore ks = KeyStore.getInstance(KeyStore.getDefaultType());
                    ks.load(null, null);
                    CertificateFactory cf = CertificateFactory.getInstance("X.509");
                    int i = 0;
                    for (String name : new String[]{"isrgrootx1.pem", "isrg-root-x2.pem", "gtsr1.pem"}) {
                        InputStream in = null;
                        try {
                            in = ctx.getAssets().open(name);
                            Certificate cert = cf.generateCertificate(in);
                            ks.setCertificateEntry("ca" + (i++), cert);
                        } catch (Throwable ignored) {
                        } finally {
                            if (in != null) {
                                try {
                                    in.close();
                                } catch (IOException ignored2) {
                                }
                            }
                        }
                    }
                    TrustManagerFactory tmf = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
                    tmf.init(ks);
                    extra = firstX509(tmf.getTrustManagers());
                }
            } catch (Throwable e) {
                App.logError("Tls", "Bundled TrustManager failed", e);
            }
            if (system == null && extra == null) {
                trust = new X509TrustManager() {
                    public void checkClientTrusted(X509Certificate[] chain, String authType) throws CertificateException {
                        throw new CertificateException("No trust manager");
                    }

                    public void checkServerTrusted(X509Certificate[] chain, String authType) throws CertificateException {
                        throw new CertificateException("No trust manager");
                    }

                    public X509Certificate[] getAcceptedIssuers() {
                        return new X509Certificate[0];
                    }
                };
            } else if (system == null) {
                trust = extra;
            } else if (extra == null) {
                trust = system;
            } else {
                trust = new CombinedTrustManager(system, extra);
            }
        }
        return trust;
    }

    private static X509TrustManager firstX509(TrustManager[] tms) {
        if (tms == null) return null;
        for (TrustManager tm : tms) {
            if (tm instanceof X509TrustManager) return (X509TrustManager) tm;
        }
        return null;
    }

    private static class CombinedTrustManager implements X509TrustManager {
        private final X509TrustManager a;
        private final X509TrustManager b;

        CombinedTrustManager(X509TrustManager a, X509TrustManager b) {
            this.a = a;
            this.b = b;
        }

        public void checkClientTrusted(X509Certificate[] chain, String authType) throws CertificateException {
            try {
                a.checkClientTrusted(chain, authType);
            } catch (CertificateException e) {
                b.checkClientTrusted(chain, authType);
            }
        }

        public void checkServerTrusted(X509Certificate[] chain, String authType) throws CertificateException {
            try {
                a.checkServerTrusted(chain, authType);
            } catch (CertificateException e) {
                b.checkServerTrusted(chain, authType);
            }
        }

        public X509Certificate[] getAcceptedIssuers() {
            X509Certificate[] x = a.getAcceptedIssuers();
            X509Certificate[] y = b.getAcceptedIssuers();
            if (x == null) x = new X509Certificate[0];
            if (y == null) y = new X509Certificate[0];
            X509Certificate[] out = new X509Certificate[x.length + y.length];
            System.arraycopy(x, 0, out, 0, x.length);
            System.arraycopy(y, 0, out, x.length, y.length);
            return out;
        }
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
