package com.truskovski.autoscaler;

import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;

public final class Main {
    public static void main(String[] args) throws Exception {
        var settings = Settings.load();
        var arguments = settings.run().resolve("node2.args");
        if (!settings.nodes().isEmpty() && !Files.isReadable(arguments)) {
            throw new IllegalStateException("Missing shared truststore settings in " + arguments);
        }
        new Autoscaler(settings, new HAProxy(settings)).run();
        }
    }

