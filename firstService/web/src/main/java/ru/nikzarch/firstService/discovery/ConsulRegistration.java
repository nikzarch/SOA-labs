package ru.nikzarch.firstService.discovery;

import jakarta.annotation.Resource;
import jakarta.enterprise.concurrent.ManagedScheduledExecutorService;
import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;
import jakarta.servlet.annotation.WebListener;
import org.kiwiproject.consul.Consul;
import org.kiwiproject.consul.model.agent.ImmutableRegCheck;
import org.kiwiproject.consul.model.agent.ImmutableRegistration;
import org.kiwiproject.consul.model.agent.Registration;
import org.kiwiproject.consul.option.ImmutableQueryParameterOptions;
import org.kiwiproject.consul.option.Options;

import java.util.Map;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

@WebListener
public class ConsulRegistration implements ServletContextListener {
    @Resource(lookup = "java:comp/DefaultManagedScheduledExecutorService")
    private ManagedScheduledExecutorService scheduler;

    private Consul client;
    private Registration registration;
    private ScheduledFuture<?> refresh;
    private boolean stopped;

    @Override
    public synchronized void contextInitialized(ServletContextEvent event) {
        if (!Boolean.parseBoolean(getEnv("consul.enabled", "CONSUL_ENABLED", "true"))) return;

        String name = getEnv("service.name", "SERVICE_NAME", "first-service");
        String address = getEnv("service.address", "SERVICE_ADDRESS", "127.0.0.1");
        int port = Integer.parseInt(getEnv("service.port", "SERVICE_PORT", "8080"));
        if (port < 1 || port > 65535) throw new IllegalArgumentException("Invalid SERVICE_PORT");
        String scheme = getEnv("service.scheme", "SERVICE_SCHEME", "http");
        String host = address.contains(":") && !address.startsWith("[") ? "[" + address + "]" : address;
        String id = getEnv("service.id", "SERVICE_ID", name + "-" + address + "-" + port);
        String health = getEnv("service.health.url", "SERVICE_HEALTH_URL",
                "https://" + host + ":" + port + "/cities?pageSize=1");

        registration = ImmutableRegistration.builder()
                .id(id).name(name).address(address).port(port)
                .meta(Map.of("scheme", scheme))
                .check(ImmutableRegCheck.builder()
                        .http(health).interval("10s").timeout("5s").tlsSkipVerify(true)
                        .deregisterCriticalServiceAfter("2m").build())
                .build();

        tryRegister(true);
        refresh = scheduler.scheduleWithFixedDelay(() -> tryRegister(false), 15, 15, TimeUnit.SECONDS);
    }

    private synchronized void tryRegister(boolean force) {
        if (stopped) return;
        try {
            if (client == null) {
                var builder = Consul.builder()
                        .withUrl(getEnv("consul.url", "CONSUL_URL", "http://127.0.0.1:8500"))
                        .withConnectTimeoutMillis(3000)
                        .withReadTimeoutMillis(5000)
                        .withWriteTimeoutMillis(5000);
                client = builder.build();
            }
            var agent = client.agentClient();
            if (!force && agent.isRegistered(registration.getId())) return;

            agent.register(registration, Options.BLANK_QUERY_OPTIONS,
                    ImmutableQueryParameterOptions.builder().replaceExistingChecks(true).build());
            System.out.println("Registered in Consul: " + registration.getId());
        } catch (RuntimeException ex) {
            System.out.println("Consul registration unsuccessful; retry in 15 seconds: " + ex.getMessage());
        }
    }

    @Override
    public synchronized void contextDestroyed(ServletContextEvent event) {
        stopped = true;
        if (refresh != null) refresh.cancel(false);
        if (client == null) return;
        try {
            client.agentClient().deregister(registration.getId());
        } catch (RuntimeException ex) {
            System.out.println("WARN Consul deregistration failed; health check will remove instance: " + ex.getMessage());
        } finally {
            client.destroy();
        }
    }

    private static String getEnv(String property, String env, String fallback) {
        String value = System.getProperty(property);
        if (value == null || value.isBlank()) value = System.getenv(env);
        return value == null || value.isBlank() ? fallback : value;
    }
}
