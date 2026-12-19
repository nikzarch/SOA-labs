package com.truskovski.autoscaler;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Properties;

record Settings(Path run, Path certificate, int minimum, List<NodeConfig> nodes,
                int poll, int high, int low, int upSeconds, int downSeconds, int startupSeconds) {

    Settings {
        if (minimum < 1 || minimum > nodes.size() + 1 || poll < 1 || low < 0 || high <= low
                || upSeconds < poll || downSeconds < poll || startupSeconds < poll
                || !certificate.toString().matches("[a-zA-Z0-9_./-]+")) {
            throw new IllegalArgumentException("Invalid ports, thresholds, intervals or CA path");
        }
    }

    static Settings load() throws IOException {
        Path home = Path.of(System.getenv("HOME"));
        Path run = home.resolve("4kurs/soa/autoscale");
        var env = System.getenv();
        if (env.getOrDefault("SECOND_HTTPS_CA_FILE", "").isBlank()) {
            throw new IllegalArgumentException("Set SECOND_HTTPS_CA_FILE to the HAProxy CA file");
        }
        Properties config = new Properties();
        try (var reader = Files.newBufferedReader(run.resolve("nodes.properties"))) {
            config.load(reader);
        }
        var nodes = readNodes(config, home, number("SECOND_NODE1_HTTPS_PORT", 28317));
        return new Settings(run, Path.of(env.get("SECOND_HTTPS_CA_FILE")).toAbsolutePath(),
                Integer.parseInt(config.getProperty("nodes.min", "1")), nodes,
                number("POLL_SECONDS", 2), number("HIGH_RATE", 5), number("LOW_RATE", 1),
                number("UP_SECONDS", 10), number("DOWN_SECONDS", 60), number("STARTUP_SECONDS", 120));
    }

    static List<NodeConfig> readNodes(Properties config, Path home, int primaryPort) throws IOException {
        int max = Integer.parseInt(required(config, "nodes.max"));
        if (max < 1 || primaryPort < 1 || primaryPort > 65535) {
            throw new IllegalArgumentException("Invalid nodes.max or primary HTTPS port");
        }
        var nodes = new ArrayList<NodeConfig>();
        var directories = new HashSet<Path>();
        var ports = new HashSet<Integer>();
        for (int id = 2; id <= max; id++) {
            String key = "node" + id;
            Path directory = Path.of(required(config, key + ".home").replace("${HOME}", home.toString())).toRealPath();
            int port = Integer.parseInt(required(config, key + ".port"));
            int offset = Integer.parseInt(required(config, key + ".offset"));
            if (offset <= 0 || port > 65535 || port <= primaryPort || port - primaryPort != offset
                    || !ports.add(port) || !directories.add(directory)
                    || !Files.isReadable(directory.resolve("bin/standalone.sh"))) {
                throw new IllegalArgumentException("Check " + key + " directory, port and offset");
            }
            nodes.add(new NodeConfig(id, directory, port, offset));
        }
        return List.copyOf(nodes);
    }

    private static String required(Properties config, String key) {
        String value = config.getProperty(key, "").strip();
        if (value.isEmpty()) {
            throw new IllegalArgumentException("Missing " + key + " in nodes.properties");
        }
        return value;
    }

    private static int number(String key, int fallback) {
        return Integer.parseInt(System.getenv().getOrDefault(key, String.valueOf(fallback)));
    }
}
