package com.truskovski.autoscaler;

import java.io.IOException;
import java.net.StandardProtocolFamily;
import java.net.UnixDomainSocketAddress;
import java.nio.ByteBuffer;
import java.nio.channels.Channels;
import java.nio.channels.SocketChannel;
import java.nio.charset.StandardCharsets;
import java.util.Timer;
import java.util.TimerTask;

record HAProxy(Settings settings) {
    private static final Timer TIMEOUTS = new Timer("haproxy-timeouts", true);

    Stats stats() throws IOException {
        return Stats.parse(exchange("show stat"));
    }

    void add(NodeConfig node) throws IOException {
        command("add server " + node.backend() + " 127.0.0.1:" + node.port()
                + " check check-ssl verify required ca-file " + settings.certificate()
                + " verifyhost localhost inter 2s fall 2 rise 2", "New server registered.");
        ready(node);
    }

    void ready(NodeConfig node) throws IOException {
        command("enable health " + node.backend());
        command("set server " + node.backend() + " state ready");
    }

    void drain(NodeConfig node) throws IOException {
        command("set server " + node.backend() + " state drain");
    }

    void remove(NodeConfig node) throws IOException {
        command("set server " + node.backend() + " state maint");
        command("del server " + node.backend(), "Server deleted.");
        if (stats().server(node) != null) {
            throw new IOException(node.name() + " is still registered");
        }
    }

    private void command(String command) throws IOException {
        command(command, "");
    }

    private void command(String command, String confirmation) throws IOException {
        String reply = exchange(command).strip();
        if (!reply.isEmpty() && !reply.equals(confirmation)) {
            throw new IOException(command + ": " + reply);
        }
    }

    private String exchange(String command) throws IOException {
        var address = UnixDomainSocketAddress.of(settings.run().resolve("haproxy.sock"));
        try (var socket = SocketChannel.open(StandardProtocolFamily.UNIX)) {
            var timeout = new TimerTask() {
                @Override
                public void run() {
                    try {
                        socket.close();
                    } catch (IOException e) {
                        System.err.println("HAProxy timeout: " + e.getMessage());
                    }
                }
            };
            TIMEOUTS.schedule(timeout, 3000);
            try {
                socket.connect(address);
                ByteBuffer request = StandardCharsets.UTF_8.encode(command + "\n");
                while (request.hasRemaining()) {
                    socket.write(request);
                }
                socket.shutdownOutput();
                return new String(Channels.newInputStream(socket).readAllBytes(), StandardCharsets.UTF_8);
            } finally {
                timeout.cancel();
            }
        }
    }
}
