package com.truskovski.controller;

import com.truskovski.model.dto.RouteLength;
import com.truskovski.service.SpecialOperationsService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/route")
@RequiredArgsConstructor
public class SpecialOperationsController {

    private final SpecialOperationsService specialOperations;

    @GetMapping("/calculate/to-largest")
    public ResponseEntity<RouteLength> routeToLargest() {
        return ResponseEntity.ok(specialOperations.routeToLargest());
    }

    @GetMapping("/calculate/to-newest")
    public ResponseEntity<RouteLength> routeToNewest() {
        return ResponseEntity.ok(specialOperations.routeToNewest());
    }

    @GetMapping("/health")
    public ResponseEntity<Void> health() {
        if (!specialOperations.ready()) {
            return ResponseEntity.status(503).build();
        }
        return ResponseEntity.ok()
                .header("X-Route-Node", System.getProperty("jboss.node.name", "local"))
                .build();
    }
}
