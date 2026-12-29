package com.actor.integration.mcp;

import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/** Small HTTP helper shared by the MCP tool providers. Returns raw response bodies. */
final class McpHttp {

    static final int MAX_RESULT_CHARS = 4000;

    private final OkHttpClient httpClient;

    McpHttp(OkHttpClient httpClient) {
        this.httpClient = httpClient;
    }

    String get(String url, String auth, String accept) throws IOException {
        return get(url, auth, accept, null, null);
    }

    String get(String url, String auth, String accept, String headerName, String headerValue) throws IOException {
        Request.Builder b = new Request.Builder().url(url).get();
        if (auth != null) b.addHeader("Authorization", auth);
        if (accept != null) b.addHeader("Accept", accept);
        if (headerName != null) b.addHeader(headerName, headerValue);
        try (Response r = httpClient.newCall(b.build()).execute()) {
            return r.body() != null ? r.body().string() : "";
        }
    }

    String post(String url, String auth, String contentType, String body) throws IOException {
        return post(url, auth, contentType, body, null, null);
    }

    String postChecked(String url, String auth, String contentType, String body) throws IOException {
        Request.Builder b = new Request.Builder().url(url)
                .post(RequestBody.create(body, MediaType.parse(contentType)))
                .addHeader("Accept", "application/json");
        if (auth != null) b.addHeader("Authorization", auth);
        try (Response r = httpClient.newCall(b.build()).execute()) {
            if (!r.isSuccessful()) throw new IOException("company-brain HTTP " + r.code());
            if (r.body() == null) throw new IOException("Leere company-brain Antwort");
            return r.body().string();
        }
    }

    String post(String url, String auth, String contentType, String body,
                String headerName, String headerValue) throws IOException {
        Request.Builder b = new Request.Builder().url(url)
                .post(RequestBody.create(body, MediaType.parse(contentType)));
        if (auth != null) b.addHeader("Authorization", auth);
        if (headerName != null) b.addHeader(headerName, headerValue);
        try (Response r = httpClient.newCall(b.build()).execute()) {
            return r.body() != null ? r.body().string() : "";
        }
    }

    String put(String url, String auth, String contentType, String body) throws IOException {
        Request.Builder b = new Request.Builder().url(url)
                .put(RequestBody.create(body, MediaType.parse(contentType)));
        if (auth != null) b.addHeader("Authorization", auth);
        try (Response r = httpClient.newCall(b.build()).execute()) {
            return r.body() != null ? r.body().string() : "";
        }
    }

    static String enc(String s) {
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }

    static String cap(String s) {
        if (s == null) return "";
        return s.length() > MAX_RESULT_CHARS ? s.substring(0, MAX_RESULT_CHARS) + "\n…[gekürzt]" : s;
    }

    static String bearerOrNull(String token) {
        return token != null && !token.isBlank() ? "Bearer " + token : null;
    }

    static String trimTrailingSlashes(String url) {
        return url.replaceAll("/+$", "");
    }

    static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}
