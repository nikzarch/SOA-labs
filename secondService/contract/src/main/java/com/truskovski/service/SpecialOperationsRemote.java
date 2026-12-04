package com.truskovski.service;

import com.truskovski.model.dto.RouteLength;

public interface SpecialOperationsRemote {
    RouteLength routeToLargest();

    RouteLength routeToNewest();

    boolean ready();
}
