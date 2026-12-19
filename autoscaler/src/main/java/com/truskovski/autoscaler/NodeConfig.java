package com.truskovski.autoscaler;

import java.nio.file.Path;

record NodeConfig(int id, Path home, int port, int offset) {
    String name() {
        return "node" + id;
    }

    String jbossName() {
        return "second-node-" + id;
    }

    String backend() {
        return "second_service_nodes/" + name();
    }
}
