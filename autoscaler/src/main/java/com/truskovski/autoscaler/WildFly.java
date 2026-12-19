package com.truskovski.autoscaler;

import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocketFactory;
import javax.net.ssl.TrustManagerFactory;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.security.cert.CertificateFactory;
import java.time.Duration;
import java.util.Arrays;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

final class WildFly {
    private final Settings settings;
    private final NodeConfig config;
    private final Path state;
    private final SSLSocketFactory tls;
    private ProcessHandle launcher;
    private String marker;
    private long deadline;
    private long retryAfter;

    WildFly(Settings settings, NodeConfig config) throws IOException, GeneralSecurityException {
        this.settings = settings;
        this.config = config;
        state = settings.run().resolve(config.name() + ".state");
        tls = trust(settings.certificate());
        if (Files.exists(state)) {
            String saved = Files.readString(state).strip();
            String[] fields = saved.split(" ", 4);
            var process = ProcessHandle.of(Long.parseLong(fields[0]));
            if (fields.length == 4 && fields[2].startsWith("-Dsoa.launch.id=")) {
                marker = fields[2];
            }
            if (process.isPresent() && matches(process.get(), saved)) {
                launcher = process.get();
                Files.writeString(state, identity(launcher));
                awaitRegistration(System.nanoTime());
            }
        }
    }

    private String identity(ProcessHandle process) throws IOException {
        var start = process.info().startInstant().orElseThrow(() -> new IOException("Unknown process start time"));
        return process.pid() + " " + start + " " + (marker == null ? "" : marker + " ") + config.home();
    }

    private boolean matches(ProcessHandle process, String saved) throws IOException {
        if (identity(process).equals(saved)) {
            return true;
        }
        if (marker == null || !saved.endsWith(" " + marker + " " + config.home())) {
            return false;
        }
        var arguments = Arrays.asList(process.info().arguments().orElse(new String[0]));
        return arguments.contains(marker) && arguments.contains("-Djboss.node.name=" + config.jbossName());
    }

    NodeConfig config() {
        return config;
    }

    void awaitRegistration(long now) {
        if (deadline == 0) {
            deadline = now + Duration.ofSeconds(settings.startupSeconds()).toNanos();
        }
    }

    boolean starting() {
        return deadline != 0;
    }

    void markReady() {
        deadline = 0;
        retryAfter = 0;
    }

    boolean canStart(long now) {
        return !running() && (retryAfter == 0 || now >= retryAfter);
    }

    void delayRestart() {
        retryAfter = System.nanoTime() + Duration.ofSeconds(30).toNanos();
    }

    boolean startupExpired(long now) {
        return starting() && now >= deadline;
    }

    boolean running() {
        return launcher != null && launcher.isAlive();
    }

    boolean hasState() {
        return Files.exists(state);
    }

    void start() throws IOException {
        delayRestart();
        if (running()) {
            throw new IOException(config.name() + " already running");
        }
        try (var probe = new ServerSocket()) {
            probe.setReuseAddress(true);
            probe.bind(new InetSocketAddress("127.0.0.1", config.port()));
        }
        marker = "-Dsoa.launch.id=" + UUID.randomUUID();
        var builder = new ProcessBuilder("sh", "bin/standalone.sh", "-b", "127.0.0.1",
                "-Djboss.node.name=" + config.jbossName(), "-Djboss.tx.node.id=second-" + config.id(),
                "-Djboss.socket.binding.port-offset=" + config.offset(), marker)
                .directory(config.home().toFile())
                .redirectErrorStream(true)
                .redirectOutput(ProcessBuilder.Redirect.appendTo(settings.run().resolve(config.name() + ".log").toFile()));
        var env = builder.environment();
        env.remove("JBOSS_HOME");
        env.remove("JBOSS_BASE_DIR");
        env.remove("JBOSS_PIDFILE");
        env.put("LAUNCH_JBOSS_IN_BACKGROUND", "true");
        env.putIfAbsent("CONSUL_URL", "http://127.0.0.1:18500");
        env.putIfAbsent("FIRST_SERVICE_SCHEME", "https");
        env.put("JAVA_OPTS", "-Xms64m -Xmx384m -XX:ActiveProcessorCount=2 @" + settings.run().resolve("node2.args"));
        env.put("_JAVA_OPTIONS", "-XX:MaxHeapSize=384m -XX:MaxMetaspaceSize=192m -Xss512k -XX:+UseSerialGC -Dorg.jboss.server.bootstrap.maxThreads=2");
        launcher = builder.start().toHandle();
        deadline = 0;
        awaitRegistration(System.nanoTime());
        try {
            Files.writeString(state, identity(launcher));
        } catch (IOException e) {
            launcher.destroy();
            throw e;
        }
    }

    void stop() throws IOException, InterruptedException {
        if (running()) {
            if (!identity(launcher).equals(Files.readString(state))) {
                throw new IOException("Refusing to signal an unverified process");
            }
            launcher.destroy();
            try {
                launcher.onExit().get(30, TimeUnit.SECONDS);
            } catch (ExecutionException | TimeoutException e) {
                throw new IOException("WildFly shutdown not confirmed", e);
            }
        }
        Files.deleteIfExists(state);
    }

    boolean ready() throws IOException {
        URI uri = URI.create("https://127.0.0.1:" + config.port() + "/secondService/route/health");
        var connection = (HttpsURLConnection) uri.toURL().openConnection();
        try {
            connection.setSSLSocketFactory(tls);
            connection.setConnectTimeout(1500);
            connection.setReadTimeout(2000);
            connection.setInstanceFollowRedirects(false);
            return connection.getResponseCode() == 200
                    && config.jbossName().equals(connection.getHeaderField("X-Route-Node"));
        } finally {
            connection.disconnect();
        }
    }

    private static SSLSocketFactory trust(Path file) throws GeneralSecurityException, IOException {
        var store = KeyStore.getInstance("PKCS12");
        store.load(null, null);
        try (var input = Files.newInputStream(file)) {
            store.setCertificateEntry("wildfly", CertificateFactory.getInstance("X.509").generateCertificate(input));
        }
        var factory = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        factory.init(store);
        var context = SSLContext.getInstance("TLS");
        context.init(null, factory.getTrustManagers(), null);
        return context.getSocketFactory();
    }
}
