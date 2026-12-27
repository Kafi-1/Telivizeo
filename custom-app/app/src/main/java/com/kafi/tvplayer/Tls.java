package com.kafi.tvplayer;

import java.io.IOException;
import java.net.InetAddress;
import java.net.Socket;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;

public class Tls {
    private static SSLSocketFactory instance;

    public static synchronized SSLSocketFactory get() {
        if (instance == null) {
            instance = new TlsFactory((SSLSocketFactory) SSLSocketFactory.getDefault());
        }
        return instance;
    }

    public static void configure(SSLSocket s) {
        try {
            List<String> supported = Arrays.asList(s.getSupportedProtocols());
            List<String> protos = new ArrayList<>();
            for (String p : new String[]{"TLSv1.2", "TLSv1.1", "TLSv1"}) {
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
