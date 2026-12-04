package ru.nikzarch.firstService.discovery;

import jakarta.annotation.Resource;
import jakarta.enterprise.concurrent.ManagedScheduledExecutorService;
import jakarta.json.Json;
import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;
import jakarta.servlet.annotation.WebListener;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

@WebListener
public class ConsulRegistration implements ServletContextListener {
    private static final Logger LOG = Logger.getLogger(ConsulRegistration.class.getName());
    @Resource(lookup = "java:comp/DefaultManagedScheduledExecutorService")
    private ManagedScheduledExecutorService scheduler;
    private HttpClient client;
    private ScheduledFuture<?> refresh;
    private String consul, token, id, registration;
    private boolean stopped;

    @Override
    public synchronized void contextInitialized(ServletContextEvent event) {
        if (!Boolean.parseBoolean(config("consul.enabled", "CONSUL_ENABLED", "true"))) return;
        client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
        consul = config("consul.url", "CONSUL_URL", "http://127.0.0.1:8500").replaceAll("/+$", "");
        token = config("consul.token", "CONSUL_HTTP_TOKEN", "");
        String name = config("service.name", "SERVICE_NAME", "first-service");
        String address = config("service.address", "SERVICE_ADDRESS", "127.0.0.1");
        int port = Integer.parseInt(config("service.port", "SERVICE_PORT", "8080"));
        if (port < 1 || port > 65535) throw new IllegalArgumentException("Invalid SERVICE_PORT");
        String scheme = config("service.scheme", "SERVICE_SCHEME", "http");
        String host = address.contains(":") && !address.startsWith("[") ? "[" + address + "]" : address;
        id = config("service.id", "SERVICE_ID", name + "-" + address + "-" + port);
        String health = config("service.health.url", "SERVICE_HEALTH_URL",
                scheme + "://" + host + ":" + port + "/cities?pageSize=1");
        registration = Json.createObjectBuilder()
                .add("ID", id).add("Name", name).add("Address", address).add("Port", port)
                .add("Meta", Json.createObjectBuilder().add("scheme", scheme))
                .add("Check", Json.createObjectBuilder().add("HTTP", health)
                        .add("Interval", "10s").add("Timeout", "5s")
                        .add("DeregisterCriticalServiceAfter", "2m"))
                .build().toString();
        // Synchronous registration attempt at deployment; retry if Consul is temporarily down.
        tryRegister(true);
        refresh = scheduler.scheduleWithFixedDelay(() -> tryRegister(false), 15, 15, TimeUnit.SECONDS);
    }

    private synchronized void tryRegister(boolean force) {
        if (stopped) return;
        try {
            if (!force) {
                int status = request("GET", "/v1/agent/service/" + encodedId(), null);
                if (status == 200) return;
                if (status != 404) throw new IOException("Consul service lookup HTTP " + status);
            }
            int status = request("PUT", "/v1/agent/service/register?replace-existing-checks=true", registration);
            if (status / 100 != 2) throw new IOException("Consul register HTTP " + status);
            LOG.info("Registered in Consul: " + id);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        } catch (IOException | RuntimeException ex) {
            LOG.log(Level.WARNING, "Consul registration unsuccessful; retry in 15 seconds", ex);
        }
    }

    @Override
    public synchronized void contextDestroyed(ServletContextEvent event) {
        stopped = true;
        if (refresh != null) refresh.cancel(false);
        if (client == null) return;
        try {
            int status = request("PUT", "/v1/agent/service/deregister/" + encodedId(), null);
            if (status / 100 != 2 && status != 404) LOG.warning("Consul deregister HTTP " + status);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        } catch (IOException | RuntimeException ex) {
            LOG.log(Level.WARNING, "Consul deregistration failed; health check will remove instance", ex);
        } finally {
            client.close();
        }
    }

    private String encodedId() {
        return URLEncoder.encode(id, StandardCharsets.UTF_8).replace("+", "%20");
    }

    private int request(String method, String path, String body) throws IOException, InterruptedException {
        var builder = HttpRequest.newBuilder(URI.create(consul + path)).timeout(Duration.ofSeconds(5));
        if (!token.isBlank()) builder.header("X-Consul-Token", token);
        if (body != null) builder.header("Content-Type", "application/json");
        return client.send(builder.method(method, body == null ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(body)).build(), HttpResponse.BodyHandlers.discarding()).statusCode();
    }

    private static String config(String property, String env, String fallback) {
        String value = System.getProperty(property);
        if (value == null || value.isBlank()) value = System.getenv(env);
        return value == null || value.isBlank() ? fallback : value;
    }
}
