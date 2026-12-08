package io.github.biswajitsarkarsystems.workforce.config;

public record PoolMetrics(
        String poolName,
        int activeConnections,
        int idleConnections,
        int totalConnections,
        int threadsAwaitingConnection,
        int maxPoolSize
) {
    public String formattedSummary() {
        return String.format(
                "Pool[%s] active=%d, idle=%d, total=%d/%d, awaiting=%d",
                poolName, activeConnections, idleConnections,
                totalConnections, maxPoolSize, threadsAwaitingConnection
        );
    }
}