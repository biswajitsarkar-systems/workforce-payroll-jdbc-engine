package io.github.biswajitsarkarsystems.workforce.config;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

public final class DatabaseConfig {

    private final String jdbcUrl;
    private final String username;
    private final String password;
    private final String poolName;
    private final int maxPoolSize;
    private final int minIdle;
    private final long connectionTimeoutMs;
    private final long idleTimeoutMs;
    private final long maxLifetimeMs;
    private final long leakDetectionThresholdMs;

    private DatabaseConfig(
            String jdbcUrl,
            String username,
            String password,
            String poolName,
            int maxPoolSize,
            int minIdle,
            long connectionTimeoutMs,
            long idleTimeoutMs,
            long maxLifetimeMs,
            long leakDetectionThresholdMs
    ) {
        this.jdbcUrl = jdbcUrl;
        this.username = username;
        this.password = password;
        this.poolName = poolName;
        this.maxPoolSize = maxPoolSize;
        this.minIdle = minIdle;
        this.connectionTimeoutMs = connectionTimeoutMs;
        this.idleTimeoutMs = idleTimeoutMs;
        this.maxLifetimeMs = maxLifetimeMs;
        this.leakDetectionThresholdMs = leakDetectionThresholdMs;
    }

    public static DatabaseConfig loadDefault() {
        return load("db.properties", "");
    }

    public static DatabaseConfig loadForTests() {
        return load("db.test.properties", "TEST_");
    }

    public static DatabaseConfig load(String classpathResource, String envPrefix) {
        Properties props = new Properties();
        try (InputStream in = DatabaseConfig.class.getClassLoader().getResourceAsStream(classpathResource)) {
            if (in != null) {
                props.load(in);
            }
        } catch (IOException e) {
            throw new IllegalStateException("Failed to read database config resource: " + classpathResource, e);
        }

        String url = resolveRequired(envPrefix + "DB_URL", props.getProperty("db.url"), classpathResource);
        String user = resolveRequired(envPrefix + "DB_USER", props.getProperty("db.user"), classpathResource);
        String pass = resolveRequired(envPrefix + "DB_PASSWORD", props.getProperty("db.password"), classpathResource);

        String poolName = props.getProperty("db.pool.name", "WorkforcePayrollHikariPool");
        int maxPoolSize = parseInt(props.getProperty("db.pool.maxSize"), 10);
        int minIdle = parseInt(props.getProperty("db.pool.minIdle"), 2);
        long connectionTimeoutMs = parseLong(props.getProperty("db.pool.connectionTimeoutMs"), 10_000L);
        long idleTimeoutMs = parseLong(props.getProperty("db.pool.idleTimeoutMs"), 300_000L);
        long maxLifetimeMs = parseLong(props.getProperty("db.pool.maxLifetimeMs"), 1_800_000L);
        long leakThresholdMs = parseLong(props.getProperty("db.pool.leakDetectionThresholdMs"), 3_000L);

        return new DatabaseConfig(
                url, user, pass, poolName,
                maxPoolSize, minIdle, connectionTimeoutMs,
                idleTimeoutMs, maxLifetimeMs, leakThresholdMs
        );
    }

    private static String resolveRequired(String envKey, String propValue, String resourceName) {
        String envValue = System.getenv(envKey);
        if (envValue != null && !envValue.isBlank()) {
            return envValue.trim();
        }
        if (propValue != null && !propValue.isBlank()) {
            return propValue.trim();
        }
        throw new IllegalStateException(
                "Missing required DB setting '" + envKey + "'. Set env var or create src/.../resources/" + resourceName
        );
    }

    private static int parseInt(String value, int fallback) {
        if (value == null || value.isBlank()) {
            return fallback;
        }
        return Integer.parseInt(value.trim());
    }

    private static long parseLong(String value, long fallback) {
        if (value == null || value.isBlank()) {
            return fallback;
        }
        return Long.parseLong(value.trim());
    }

    public String getJdbcUrl() {
        return jdbcUrl;
    }

    public String getUsername() {
        return username;
    }

    public String getPassword() {
        return password;
    }

    public String getPoolName() {
        return poolName;
    }

    public int getMaxPoolSize() {
        return maxPoolSize;
    }

    public int getMinIdle() {
        return minIdle;
    }

    public long getConnectionTimeoutMs() {
        return connectionTimeoutMs;
    }

    public long getIdleTimeoutMs() {
        return idleTimeoutMs;
    }

    public long getMaxLifetimeMs() {
        return maxLifetimeMs;
    }

    public long getLeakDetectionThresholdMs() {
        return leakDetectionThresholdMs;
    }
}