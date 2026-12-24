package api.utils;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.Properties;

/**
 * Settings for the environment named by {@code TEST_ENV} ({@code dev} by default), read from
 * {@code config/<environment>.properties}. An environment variable overrides a setting: {@code API_BASE_URL}
 * overrides {@code api.base.url}.
 */
public final class ConfigReader {

    private static final Properties SETTINGS = load(System.getenv().getOrDefault("TEST_ENV", "dev"));

    private ConfigReader() {
    }

    public static String baseUrl() { return get("api.base.url"); }

    public static int timeoutMillis() { return Integer.parseInt(get("api.timeout.ms")); }

    private static String get(String name) {
        String override = System.getenv(name.toUpperCase().replace('.', '_'));
        String value = override == null || override.isBlank() ? SETTINGS.getProperty(name) : override;
        if (value == null) {
            throw new IllegalStateException("Missing setting: " + name);
        }
        return value.strip();
    }

    private static Properties load(String environment) {
        String file = "/config/" + environment + ".properties";
        try (InputStream in = ConfigReader.class.getResourceAsStream(file)) {
            if (in == null) {
                throw new IllegalStateException("No settings for this environment: " + file);
            }
            Properties settings = new Properties();
            settings.load(in);
            return settings;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
