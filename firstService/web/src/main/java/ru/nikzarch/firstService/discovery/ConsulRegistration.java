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
import java.util.logging.Level;
import java.util.logging.Logger;

@WebListener
public class ConsulRegistration implements ServletContextListener {

    private static final Logger LOG =
            Logger.getLogger(ConsulRegistration.class.getName());

    private final ConsulConfig config = new ConsulConfig();

    @Resource(lookup = "java:comp/DefaultManagedScheduledExecutorService")
    private ManagedScheduledExecutorService scheduler;

    private Consul client;
    private Registration registration;
    private ScheduledFuture<?> refresh;
    private boolean stopped;

    @Override
    public synchronized void contextInitialized(ServletContextEvent event) {
        if (!config.getBoolean("consul.enabled")) {
            return;
        }

        registration = createRegistration();

        int interval = config.getInt("consul.retry.interval");

        tryRegister(true);

        refresh = scheduler.scheduleWithFixedDelay(
                () -> tryRegister(false),
                interval,
                interval,
                TimeUnit.SECONDS
        );
    }

    private Consul createClient() {
        return Consul.builder()
                .withUrl(config.get("consul.url"))
                .withConnectTimeoutMillis(config.getInt("consul.connect.timeout"))
                .withReadTimeoutMillis(config.getInt("consul.read.timeout"))
                .withWriteTimeoutMillis(config.getInt("consul.write.timeout"))
                .build();
    }

    private Registration createRegistration() {
        String name = config.get("service.name");
        String address = config.get("service.address");
        String scheme = config.get("service.scheme");
        int port = config.getInt("service.port");

        if (port < 1 || port > 65535) {
            throw new IllegalArgumentException("Invalid service.port");
        }

        String id = config.get(
                "service.id",
                "%s-%s-%d".formatted(name, address, port)
        );

        String host = address.contains(":") && !address.startsWith("[")
                ? "[" + address + "]"
                : address;

        String health = config.get(
                "service.health.url",
                "%s://%s:%d%s".formatted(
                        scheme,
                        host,
                        port,
                        config.get("service.health.path")
                )
        );

        var check = ImmutableRegCheck.builder()
                .http(health)
                .interval(config.get("service.health.interval"))
                .timeout(config.get("service.health.timeout"))
                .tlsSkipVerify(config.getBoolean("service.health.tls.skip.verify"))
                .deregisterCriticalServiceAfter(
                        config.get("service.health.deregister.after"))
                .build();

        return ImmutableRegistration.builder()
                .id(id)
                .name(name)
                .address(address)
                .port(port)
                .meta(Map.of("scheme", scheme))
                .check(check)
                .build();
    }

    private synchronized void tryRegister(boolean force) {
        if (stopped) {
            return;
        }

        try {
            if (client == null) {
                client = createClient();
            }

            var agent = client.agentClient();

            if (!force && agent.isRegistered(registration.getId())) {
                return;
            }

            agent.register(
                    registration,
                    Options.BLANK_QUERY_OPTIONS,
                    ImmutableQueryParameterOptions.builder()
                            .replaceExistingChecks(true)
                            .build()
            );

            LOG.info("Registered in Consul: " + registration.getId());

        } catch (RuntimeException ex) {
            LOG.log(Level.WARNING, "Consul registration failed", ex);
        }
    }

    @Override
    public synchronized void contextDestroyed(ServletContextEvent event) {
        stopped = true;

        if (refresh != null) {
            refresh.cancel(false);
        }

        if (client == null) {
            return;
        }

        try {
            client.agentClient().deregister(registration.getId());
        } catch (RuntimeException ex) {
            LOG.log(Level.WARNING, "Consul deregistration failed", ex);
        } finally {
            client.destroy();
        }
    }
}