package ru.nikzarch.firstService.discovery;

import java.io.IOException;
import java.util.Locale;
import java.util.Properties;

public class ConsulConfig {

    private final Properties properties = new Properties();

    public ConsulConfig() {
        try (var input = getClass().getResourceAsStream("/consul.properties")) {
            if (input == null) {
                throw new IllegalStateException("consul.properties not found");
            }

            properties.load(input);
        } catch (IOException e) {
            throw new IllegalStateException("Cannot load Consul configuration", e);
        }
    }

    public String get(String key) {
        String env = key.replace('.', '_').toUpperCase(Locale.ROOT);
        String value = System.getProperty(key);

        if (value == null || value.isBlank()) {
            value = System.getenv(env);
        }

        return value == null || value.isBlank()
                ? properties.getProperty(key)
                : value;
    }

    public String get(String key, String fallback) {
        String value = get(key);
        return value == null ? fallback : value;
    }

    public int getInt(String key) {
        return Integer.parseInt(get(key));
    }

    public boolean getBoolean(String key) {
        return Boolean.parseBoolean(get(key));
    }
}