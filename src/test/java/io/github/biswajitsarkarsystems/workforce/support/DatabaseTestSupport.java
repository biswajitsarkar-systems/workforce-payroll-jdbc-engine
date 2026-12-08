package io.github.biswajitsarkarsystems.workforce.support;

import io.github.biswajitsarkarsystems.workforce.config.DataSourceProvider;
import io.github.biswajitsarkarsystems.workforce.config.DatabaseConfig;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;

public final class DatabaseTestSupport {

    private static final Path SCHEMA_SQL = Path.of("sql", "01_schema.sql");
    private static final Path SEED_SQL = Path.of("sql", "02_seed.sql");

    private DatabaseTestSupport() {
    }

    public static DataSourceProvider createTestPool() {
        DatabaseConfig config = DatabaseConfig.loadForTests();
        if (!config.getJdbcUrl().toLowerCase().contains("_test")) {
            throw new IllegalStateException(
                    "Refusing to run destructive integration tests on non-test database URL: " + config.getJdbcUrl()
            );
        }
        return new DataSourceProvider(config);
    }

    public static void resetSchemaAndSeed(DataSourceProvider pool) {
        try (Connection conn = pool.getConnection()) {
            executeSqlScript(conn, SCHEMA_SQL);
            executeSqlScript(conn, SEED_SQL);
        } catch (SQLException | IOException ex) {
            throw new IllegalStateException("Failed to reset test database schema and seed data", ex);
        }
    }

    /**
     * Parses and executes MySQL scripts including DELIMITER blocks (triggers) and session variables.
     */
    private static void executeSqlScript(Connection conn, Path scriptPath) throws IOException, SQLException {
        List<String> lines = Files.readAllLines(scriptPath, StandardCharsets.UTF_8);
        String delimiter = ";";
        StringBuilder buffer = new StringBuilder();

        try (Statement stmt = conn.createStatement()) {
            for (String rawLine : lines) {
                String trimmed = rawLine.trim();
                if (trimmed.isEmpty() || trimmed.startsWith("--")) {
                    continue;
                }
                if (trimmed.regionMatches(true, 0, "DELIMITER ", 0, "DELIMITER ".length())) {
                    delimiter = trimmed.substring("DELIMITER ".length()).trim();
                    continue;
                }

                buffer.append(rawLine).append('\n');
                String current = buffer.toString().trim();
                if (current.endsWith(delimiter)) {
                    String sql = current.substring(0, current.length() - delimiter.length()).trim();
                    if (!sql.isEmpty()) {
                        stmt.execute(sql);
                    }
                    buffer.setLength(0);
                }
            }

            String trailing = buffer.toString().trim();
            if (!trailing.isEmpty()) {
                stmt.execute(trailing);
            }
        }
    }
}