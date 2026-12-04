package com.truskovski.service;

import com.truskovski.model.dto.RouteLength;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class SpecialOperationsService {
    private final SpecialOperationsRemote remote;

    public RouteLength routeToLargest() {
        return remote.routeToLargest();
    }

    public RouteLength routeToNewest() {
        return remote.routeToNewest();
    }

    public boolean ready() {
        return remote.ready();
    }
}
