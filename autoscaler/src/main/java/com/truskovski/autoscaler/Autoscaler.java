package com.truskovski.autoscaler;

import java.io.IOException;
import java.security.GeneralSecurityException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

final class Autoscaler {
    private final Settings settings;
    private final HAProxy proxy;
    private final List<WildFly> nodes = new ArrayList<>();
    private final LoadWindow load;
    private WildFly draining;

    Autoscaler(Settings settings, HAProxy proxy) throws IOException, GeneralSecurityException {
        this.settings = settings;
        this.proxy = proxy;
        load = new LoadWindow(settings);
        for (var config : settings.nodes()) {
            nodes.add(new WildFly(settings, config));
        }
    }

    void run() throws InterruptedException {
        while (true) {
            try {
                tick(proxy.stats());
            } catch (IOException | NumberFormatException e) {
                load.reset();
                draining = null;
                System.err.println("Scaling paused: " + e.getMessage());
            }
            Thread.sleep(Duration.ofSeconds(settings.poll()));
        }
    }

    private void tick(Stats stats) throws IOException, InterruptedException {
        long now = System.nanoTime();
        int count = stats.available(settings.nodes());
        if (draining != null && stats.server(draining.config()) != null
                && stats.server(draining.config()).status().startsWith("DRAIN")) {
            count++;
        }
        var decision = load.sample(stats.total(), now, Math.max(count, 1));
        System.out.printf("%.1f sessions/s, node1=%s, managed=%s%n", load.rate(),
                stats.primaryUp() ? "UP" : "unavailable", stats.servers().keySet());

        boolean stable = true;
        for (var node : nodes) {
            if (!reconcile(node, stats, now)) {
                stable = false;
            }
        }
        if (!stable) {
            load.reset();
            cancelDrain();
            return;
        }
        if (stats.primaryUp() && count > settings.minimum() && decision == LoadWindow.Decision.STOP) {
            for (var node : nodes.reversed()) {
                var server = stats.server(node.config());
                if (node == draining || server != null && server.status().equals("UP")) {
                    scaleDown(node, stats);
                    return;
                }
            }
            return;
        }
        cancelDrain();
        if (count < settings.minimum() || decision == LoadWindow.Decision.START) {
            for (var node : nodes) {
                if (node.canStart(now)) {
                    load.reset();
                    System.out.println("Starting " + node.config().name());
                    node.start();
                    return;
                }
            }
        }
    }

    private boolean reconcile(WildFly node, Stats stats, long now) throws IOException, InterruptedException {
        var config = node.config();
        var server = stats.server(config);
        if (!node.running()) {
            if (draining == node) {
                draining = null;
            }
            if (server != null) {
                if (!node.hasState() || !server.idle() || !server.status().startsWith("DOWN")) {
                    throw new IOException(config.name() + " registered without a known launcher");
                }
                proxy.remove(config);
                node.stop();
                return false;
            }
            return true;
        }
        if (server != null && server.status().equals("UP")) {
            if (node.starting()) {
                node.markReady();
                load.reset();
                System.out.println(config.name() + " is UP");
                return false;
            }
            return true;
        }
        if (server != null && (server.status().startsWith("DRAIN") || server.status().startsWith("MAINT"))) {
            if (node == draining && server.status().startsWith("DRAIN")) {
                return true;
            }
            proxy.ready(config);
            return false;
        }
        node.awaitRegistration(now);
        if (node.startupExpired(now) && (server == null || server.idle() && server.status().startsWith("DOWN"))) {
            System.err.println(config.name() + " health timeout");
            if (server != null) {
                proxy.remove(config);
            }
            node.stop();
            node.delayRestart();
        } else if (server == null && node.ready()) {
            proxy.add(config);
            System.out.println("Registered " + config.name());
        } else if (server != null && server.status().equals("DOWN")) {
            return true;
        }
        return false;
    }

    private void cancelDrain() throws IOException {
        if (draining != null) {
            proxy.ready(draining.config());
            draining = null;
        }
    }

    private void scaleDown(WildFly node, Stats stats) throws IOException, InterruptedException {
        var config = node.config();
        if (draining != node) {
            cancelDrain();
            proxy.drain(config);
            draining = node;
            System.out.println("Draining " + config.name());
        } else if (stats.server(config).idle()) {
            proxy.remove(config);
            draining = null;
            var remaining = proxy.stats();
            if (!remaining.primaryUp() || remaining.available(settings.nodes()) < settings.minimum()) {
                proxy.add(config);
                return;
            }
            node.stop();
            load.reset();
            System.out.println("Removed and stopped " + config.name());
        }
    }
}
