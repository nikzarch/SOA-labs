package com.truskovski.autoscaler;

import java.io.IOException;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

record Stats(long total, boolean primaryUp, Map<String, Server> servers) {
    Server server(NodeConfig node) {
        return servers.get(node.name());
    }

    int available(Iterable<NodeConfig> nodes) {
        int count = primaryUp ? 1 : 0;
        for (var node : nodes) {
            Server server = server(node);
            if (server != null && server.status().equals("UP")) {
                count++;
            }
        }
        return count;
    }

    record Server(String status, long active, long queued) {
        boolean idle() {
            return active == 0 && queued == 0;
        }
    }

    static Stats parse(String csv) throws IOException {
        var lines = csv.lines().iterator();
        if (!lines.hasNext()) {
            throw new IOException("Empty HAProxy response");
        }
        var fields = Arrays.asList(lines.next().replaceFirst("^# *", "").split(","));
        int total = fields.indexOf("stot");
        int status = fields.indexOf("status");
        int active = fields.indexOf("scur");
        int queue = fields.indexOf("qcur");
        if (total < 0 || status < 0 || active < 0 || queue < 0) {
            throw new IOException("Invalid show stat header");
        }
        long sessions = -1;
        String primary = null;
        var servers = new HashMap<String, Server>();
        while (lines.hasNext()) {
            String line = lines.next();
            if (line.isBlank()) {
                continue;
            }
            String[] row = line.split(",", -1);
            if (row.length <= Math.max(Math.max(active, queue), Math.max(total, status))) {
                throw new IOException("Truncated show stat row");
            }
            if (row[0].equals("second_service_https") && row[1].equals("FRONTEND")) {
                sessions = Long.parseLong(row[total]);
            } else if (row[0].equals("second_service_nodes")) {
                if (row[1].equals("node1")) {
                    primary = row[status];
                } else if (row[1].startsWith("node")) {
                    servers.put(row[1], new Server(row[status], Long.parseLong(row[active]), Long.parseLong(row[queue])));
                }
            }
        }
        if (sessions < 0 || primary == null) {
            throw new IOException("Missing second_service_https or node1");
        }
        return new Stats(sessions, primary.equals("UP"), Map.copyOf(servers));
    }
}
