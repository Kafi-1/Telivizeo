package com.kafi.tvplayer;

import java.io.IOException;

import javax.net.ssl.SSLException;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

public class Http {
    public static String get(String urlStr) throws Exception {
        OkHttpClient client = Net.client();
        Request req = new Request.Builder()
                .url(urlStr.trim())
                .header("User-Agent", "Mozilla/5.0 (Linux; Android) TVPlayer")
                .header("Accept", "*/*")
                .build();
        Response resp = null;
        try {
            resp = client.newCall(req).execute();
            if (!resp.isSuccessful()) throw new Exception("HTTP " + resp.code());
            ResponseBody body = resp.body();
            if (body == null) throw new Exception("Empty response");
            return body.string();
        } catch (SSLException e) {
            throw new Exception("SSL/TLS handshake failed - server needs TLS 1.2+");
        } catch (IOException e) {
            throw new Exception("Network error: " + e.getMessage());
        } finally {
            if (resp != null) resp.close();
        }
    }
}
