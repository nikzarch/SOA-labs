package com.truskovski.service;

import jakarta.json.JsonArray;
import jakarta.json.JsonObject;

import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

final class CityServiceDiscovery {

    public URI resolve(JsonHttpClient http) throws IOException, URISyntaxException {
        String directUrl = System.getenv("FIRST_SERVICE_URL");
        if (directUrl != null && !directUrl.isBlank()) {
            return URI.create(directUrl);
        }

        String consulUrl = setting("CONSUL_URL", setting("CONSUL_HTTP_ADDR", "http://127.0.0.1:8500"));
        String serviceName = setting("CONSUL_FIRST_SERVICE_NAME", "first-service");
        String encodedName = URLEncoder.encode(serviceName, StandardCharsets.UTF_8).replace("+", "%20");
        String lookupUrl = consulUrl.replaceFirst("/+$", "") + "/v1/health/service/" + encodedName;
        String token = System.getenv("CONSUL_HTTP_TOKEN");
        var response = http.get(URI.create(lookupUrl + "?passing=true"), token);
        if (response instanceof JsonArray passingInstances && passingInstances.isEmpty()) {
            response = http.get(URI.create(lookupUrl), token);
        }

        if (response instanceof JsonArray instances) {
            for (var instance : instances.getValuesAs(JsonObject.class)) {
                JsonObject service = instance.getJsonObject("Service");
                String address = service.getString("Address", "");
                if (address.isBlank()) {
                    address = instance.getJsonObject("Node").getString("Address");
                }
                int port = service.getInt("Port", 0);
                JsonObject metadata = service.getJsonObject("Meta");
                String scheme = metadata == null ? "" : metadata.getString("scheme", "");
                if (scheme.isBlank()) {
                    scheme = setting("FIRST_SERVICE_SCHEME", "http");
                }
                if (isHttp(scheme) && !address.isBlank() && port > 0 && port <= 65535) {
                    var endpoint = new URI(scheme, null,
                            address, port, setting("FIRST_SERVICE_PATH", "/cities"), null, null);
                    if (endpoint.getHost() != null) {
                        return endpoint;
                    }
                }
            }
        }
        throw new IOException("No usable city service instance in Consul");
    }

    private boolean isHttp(String scheme) {
        return "http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme);
    }

    private String setting(String key, String fallback) {
        String value = System.getenv(key);
        return value == null || value.isBlank() ? fallback : value;
    }
}
