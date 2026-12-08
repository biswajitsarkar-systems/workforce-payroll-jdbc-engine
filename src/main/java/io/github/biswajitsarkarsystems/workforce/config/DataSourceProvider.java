package io.github.biswajitsarkarsystems.workforce.config;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import com.zaxxer.hikari.HikariPoolMXBean;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

public final class DataSourceProvider implements AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(DataSourceProvider.class);

    private final HikariDataSource dataSource;
    private final int maxPoolSize;

    public DataSourceProvider(DatabaseConfig config) {
        HikariConfig hikari = new HikariConfig();
        hikari.setPoolName(config.getPoolName());
        hikari.setJdbcUrl(config.getJdbcUrl());
        hikari.setUsername(config.getUsername());
        hikari.setPassword(config.getPassword());

        hikari.setMaximumPoolSize(config.getMaxPoolSize());
        hikari.setMinimumIdle(config.getMinIdle());
        hikari.setConnectionTimeout(config.getConnectionTimeoutMs());
        hikari.setIdleTimeout(config.getIdleTimeoutMs());
        hikari.setMaxLifetime(config.getMaxLifetimeMs());
        hikari.setLeakDetectionThreshold(config.getLeakDetectionThresholdMs());

        // MySQL Connector/J performance & true multi-row batching optimizations
        hikari.addDataSourceProperty("cachePrepStmts", "true");
        hikari.addDataSourceProperty("prepStmtCacheSize", "250");
        hikari.addDataSourceProperty("prepStmtCacheSqlLimit", "2048");
        hikari.addDataSourceProperty("useServerPrepStmts", "true");
        hikari.addDataSourceProperty("rewriteBatchedStatements", "true");

        this.maxPoolSize = config.getMaxPoolSize();
        this.dataSource = new HikariDataSource(hikari);
        log.info("Initialized HikariCP pool '{}' (maxSize={}, leakDetection={}ms)",
                config.getPoolName(), config.getMaxPoolSize(), config.getLeakDetectionThresholdMs());
    }

    public DataSource getDataSource() {
        return dataSource;
    }

    public Connection getConnection() throws SQLException {
        return dataSource.getConnection();
    }

    public boolean isHealthy() {
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT 1");
             ResultSet rs = ps.executeQuery()) {
            return rs.next() && rs.getInt(1) == 1;
        } catch (SQLException e) {
            log.error("Database health check failed: {}", e.getMessage());
            return false;
        }
    }

    public PoolMetrics getPoolMetrics() {
        HikariPoolMXBean bean = dataSource.getHikariPoolMXBean();
        if (bean == null) {
            return new PoolMetrics(dataSource.getPoolName(), 0, 0, 0, 0, maxPoolSize);
        }
        return new PoolMetrics(
                dataSource.getPoolName(),
                bean.getActiveConnections(),
                bean.getIdleConnections(),
                bean.getTotalConnections(),
                bean.getThreadsAwaitingConnection(),
                maxPoolSize
        );
    }

    @Override
    public void close() {
        if (!dataSource.isClosed()) {
            log.info("Shutting down HikariCP pool '{}'", dataSource.getPoolName());
            dataSource.close();
        }
    }
}