package com.kafi.tvplayer;

import java.io.IOException;

import javax.net.ssl.SSLException;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

public class Http {
    public static String get(String urlStr) throws Exception {
        String url = urlStr == null ? "" : urlStr.trim();
        Response resp = null;
        try {
            OkHttpClient client = Net.client();
            Request req = new Request.Builder()
                    .url(url)
                    .header("User-Agent", "Mozilla/5.0 (Linux; Android) TVPlayer")
                    .header("Accept", "*/*")
                    .build();
            resp = client.newCall(req).execute();
            if (!resp.isSuccessful()) {
                Exception e = new Exception("HTTP " + resp.code() + " for " + url);
                App.logError("Http", "Bad response url=" + url, e);
                throw e;
            }
            ResponseBody body = resp.body();
            if (body == null) throw new Exception("Empty response from " + url);
            return body.string();
        } catch (SSLException e) {
            App.logError("Http", "SSL failed url=" + url, e);
            throw new Exception("SSL/TLS handshake failed - server needs TLS 1.2+ [" + url + "]", e);
        } catch (IOException e) {
            App.logError("Http", "Network error url=" + url, e);
            throw new Exception("Network error: " + e + " [" + url + "]", e);
        } catch (Exception e) {
            if (!(e.getMessage() != null && e.getMessage().contains(url))) {
                App.logError("Http", "Request failed url=" + url, e);
            }
            throw e;
        } catch (Throwable e) {
            App.logError("Http", "Unexpected error url=" + url, e);
            throw new Exception("Unexpected error: " + e + " [" + url + "]", e);
        } finally {
            if (resp != null) resp.close();
        }
    }
}
