package com.truskovski.service;

import com.truskovski.controller.exceptions.CitesEmptyException;
import com.truskovski.controller.exceptions.UnreachableServiceException;
import com.truskovski.model.dto.RouteLength;
import jakarta.annotation.PreDestroy;
import jakarta.annotation.security.PermitAll;
import jakarta.ejb.Remote;
import jakarta.ejb.Stateless;
import jakarta.ejb.TransactionAttribute;
import jakarta.ejb.TransactionAttributeType;
import jakarta.json.JsonArray;
import jakarta.json.JsonException;
import jakarta.json.JsonObject;
import jakarta.json.JsonValue;

import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;

@Stateless
@Remote(SpecialOperationsRemote.class)
@PermitAll
public class SpecialOperationsBean implements SpecialOperationsRemote {
    private final JsonHttpClient http = new JsonHttpClient();
    private final CityServiceDiscovery discovery = new CityServiceDiscovery();

    @PreDestroy
    void closeHttpClient() {
        http.close();
    }

    @Override
    public RouteLength routeToLargest() {
        return calculateRoute("area");
    }

    @Override
    public RouteLength routeToNewest() {
        return calculateRoute("creationDate");
    }

    @Override
    public boolean ready() {
        return true;
    }

    private RouteLength calculateRoute(String sortField) {
        JsonValue page;
        try {
            URI endpoint = discovery.resolve(http);
            if (endpoint.getRawFragment() != null) {
                throw new IllegalArgumentException("City service URL must not have a fragment");
            }
            String separator = endpoint.getRawQuery() == null ? "?" : "&";
            URI request = URI.create(endpoint.toASCIIString() + separator
                    + "page=1&pageSize=1&orderedBy=" + sortField + ":desc&orderedBy=id:asc");
            page = http.get(request, null);
        } catch (IOException | URISyntaxException | IllegalArgumentException
                 | JsonException | ClassCastException | NullPointerException exception) {
            throw new UnreachableServiceException("error.first-service.unavailable");
        }

        if (!(page instanceof JsonObject object) || !(object.get("content") instanceof JsonArray cities)) {
            throw invalidResponse();
        }
        if (cities.isEmpty()) {
            throw new CitesEmptyException("error.cities.empty");
        }
        try {
            var coordinates = cities.getJsonObject(0).getJsonObject("coordinates");
            double x = coordinates.getJsonNumber("x").doubleValue();
            double y = coordinates.getJsonNumber("y").doubleValue();
            return new RouteLength(Math.sqrt(Math.pow(x, 2) + Math.pow(y, 2)));
        } catch (ClassCastException | NullPointerException exception) {
            throw invalidResponse();
        }
    }

    private UnreachableServiceException invalidResponse() {
        return new UnreachableServiceException("error.first-service.invalid-response");
    }
}
