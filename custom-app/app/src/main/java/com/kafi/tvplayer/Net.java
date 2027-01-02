package com.kafi.tvplayer;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import okhttp3.Cookie;
import okhttp3.CookieJar;
import okhttp3.Dns;
import okhttp3.HttpUrl;
import okhttp3.OkHttpClient;

import java.util.HashMap;
import java.util.List;
import java.util.ArrayList;
import java.util.Map;

public class Net {
    private static volatile OkHttpClient client;

    // In-memory session cookie jar (e.g. Xtream/portal logins that need session cookies).
    private static final Map<String, List<Cookie>> COOKIES = new HashMap<>();
    private static final CookieJar SESSION_COOKIES = new CookieJar() {
        @Override
        public void saveFromResponse(HttpUrl url, List<Cookie> cookies) {
            synchronized (COOKIES) {
                COOKIES.put(url.host(), new ArrayList<>(cookies));
            }
        }

        @Override
        public List<Cookie> loadForRequest(HttpUrl url) {
            synchronized (COOKIES) {
                List<Cookie> stored = COOKIES.get(url.host());
                List<Cookie> valid = new ArrayList<>();
                if (stored != null) {
                    for (Cookie c : stored) {
                        if (c.matches(url)) valid.add(c);
                    }
                }
                return valid;
            }
        }
    };

    private static final Dns IPV4_DNS = new Dns() {
        @Override
        public List<InetAddress> lookup(String hostname) throws UnknownHostException {
            List<InetAddress> all = Dns.SYSTEM.lookup(hostname);
            List<InetAddress> v4 = new ArrayList<>();
            for (InetAddress a : all) {
                if (a instanceof Inet4Address) v4.add(a);
            }
            return v4.isEmpty() ? all : v4;
        }
    };

    public static OkHttpClient client() {
        if (client == null) {
            synchronized (Net.class) {
                if (client == null) {
                    OkHttpClient.Builder b = new OkHttpClient.Builder()
                            .dns(IPV4_DNS)
                            .cookieJar(SESSION_COOKIES)
                            .connectTimeout(20, TimeUnit.SECONDS)
                            .readTimeout(30, TimeUnit.SECONDS)
                            .writeTimeout(30, TimeUnit.SECONDS)
                            .followRedirects(true)
                            .followSslRedirects(true);
                    try {
                        b.sslSocketFactory(Tls.get(), Tls.trustManager());
                    } catch (Throwable e) {
                        App.logError("Net", "Custom TLS setup failed, using system default", e);
                    }
                    client = b.build();
                }
            }
        }
        return client;
    }
}
