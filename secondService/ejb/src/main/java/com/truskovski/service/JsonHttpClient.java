package com.truskovski.service;

import jakarta.json.Json;
import jakarta.json.JsonValue;
import org.apache.hc.client5.http.classic.methods.HttpGet;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.core5.http.ClassicHttpResponse;
import org.apache.hc.core5.http.ContentType;
import org.apache.hc.core5.http.HttpHeaders;
import org.apache.hc.core5.http.HttpStatus;
import org.apache.hc.core5.io.CloseMode;

import java.io.IOException;
import java.net.URI;

final class JsonHttpClient {
    private final CloseableHttpClient client = ApacheHttpClientConfig.createClient();

    JsonValue get(URI uri, String consulToken) throws IOException {
        requireHttpUri(uri);
        var request = new HttpGet(uri);
        request.setHeader(HttpHeaders.ACCEPT, ContentType.APPLICATION_JSON.getMimeType());
        if (consulToken != null && !consulToken.isBlank()) {
            request.setHeader("X-Consul-Token", consulToken);
        }

        return client.execute(request, JsonHttpClient::readJson);
    }

    void close() {
        client.close(CloseMode.GRACEFUL);
    }

    private static void requireHttpUri(URI uri) {
        String scheme = uri.getScheme();
        if (!("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme))
                || uri.getHost() == null) {
            throw new IllegalArgumentException("Expected an HTTP or HTTPS URL");
        }
    }

    private static JsonValue readJson(ClassicHttpResponse response) throws IOException {
        int status = response.getCode();
        if (status < 200 || status >= 300) {
            throw new IOException("Unexpected HTTP response: " + status);
        }

        var entity = response.getEntity();
        if (status == HttpStatus.SC_NO_CONTENT || entity == null || entity.getContentLength() == 0) {
            return JsonValue.NULL;
        }
        try (var input = entity.getContent(); var reader = Json.createReader(input)) {
            return reader.readValue();
        }
    }
}
