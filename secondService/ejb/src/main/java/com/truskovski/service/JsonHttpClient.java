package com.truskovski.service;

import jakarta.json.Json;
import jakarta.json.JsonValue;

import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URI;

final class JsonHttpClient {

    public JsonValue get(URI uri, String consulToken) throws IOException {
        String scheme = uri.getScheme();
        if (!("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme))
                || uri.getHost() == null) {
            throw new IllegalArgumentException("Expected an HTTP or HTTPS URL");
        }
        var connection = (HttpURLConnection) uri.toURL().openConnection();
        try {
            connection.setConnectTimeout(3000);
            connection.setReadTimeout(5000);
            connection.setInstanceFollowRedirects(false);
            connection.setRequestProperty("Accept", "application/json");
            if (consulToken != null && !consulToken.isBlank()) {
                connection.setRequestProperty("X-Consul-Token", consulToken);
            }
            int status = connection.getResponseCode();
            if (status < 200 || status >= 300) {
                throw new IOException("Unexpected HTTP response: " + status);
            }
            if (status == HttpURLConnection.HTTP_NO_CONTENT || connection.getContentLengthLong() == 0) {
                return JsonValue.NULL;
            }
            try (var input = connection.getInputStream(); var reader = Json.createReader(input)) {
                return reader.readValue();
            }
        } finally {
            connection.disconnect();
        }
    }
}
