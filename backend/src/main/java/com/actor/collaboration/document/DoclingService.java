package com.actor.collaboration.document;

import okhttp3.*;
import org.json.JSONArray;
import org.json.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.Optional;
import java.util.concurrent.TimeUnit;

/**
 * Optional integration with Docling-serve for converting PDF/DOCX/etc. to Markdown.
 * Set DOCLING_ENABLED=true and DOCLING_URL to enable. Falls back gracefully if unavailable.
 *
 * Docling-serve API: POST /v1alpha/convert/file (multipart, field "files")
 */
@Service
public class DoclingService {

    private static final Logger log = LoggerFactory.getLogger(DoclingService.class);
    private static final MediaType OCTET_STREAM = MediaType.parse("application/octet-stream");

    @Value("${actor.docling.enabled:false}")
    private boolean enabled;

    @Value("${actor.docling.url:http://localhost:5001}")
    private String doclingUrl;

    private final OkHttpClient http = new OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .build();

    /**
     * Sends file bytes to Docling and returns the extracted Markdown text.
     * Returns empty if Docling is disabled, unavailable, or conversion fails.
     */
    public Optional<String> convertToMarkdown(byte[] fileBytes, String originalFilename) {
        if (!enabled) return Optional.empty();

        RequestBody multipart = new MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("files", originalFilename,
                RequestBody.create(fileBytes, OCTET_STREAM))
            .build();

        Request req = new Request.Builder()
            .url(doclingUrl + "/v1alpha/convert/file")
            .post(multipart)
            .build();

        try (Response resp = http.newCall(req).execute()) {
            if (!resp.isSuccessful() || resp.body() == null) {
                log.warn("Docling conversion failed HTTP {}: {}", resp.code(), originalFilename);
                return Optional.empty();
            }
            return extractMarkdown(resp.body().string());
        } catch (Exception e) {
            log.warn("Docling conversion error for {}: {}", originalFilename, e.getMessage());
            return Optional.empty();
        }
    }

    private Optional<String> extractMarkdown(String body) {
        try {
            JSONObject json = new JSONObject(body);
            // Format: {"documents": [{"content": "..."}]}
            if (json.has("documents")) {
                JSONArray docs = json.getJSONArray("documents");
                if (!docs.isEmpty()) {
                    String md = docs.getJSONObject(0).optString("content", "").trim();
                    return md.isEmpty() ? Optional.empty() : Optional.of(md);
                }
            }
            // Fallback format: {"output": {"markdown": "..."}}
            if (json.has("output")) {
                String md = json.getJSONObject("output").optString("markdown", "").trim();
                return md.isEmpty() ? Optional.empty() : Optional.of(md);
            }
        } catch (Exception e) {
            log.warn("Could not parse Docling response: {}", e.getMessage());
        }
        return Optional.empty();
    }
}
