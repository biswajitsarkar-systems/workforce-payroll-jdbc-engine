package io.github.biswajitsarkarsystems.workforce.tx;

import io.github.biswajitsarkarsystems.workforce.exception.SqlExceptionTranslator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Savepoint;
import java.util.Objects;

public final class TransactionManager {

    private static final Logger log = LoggerFactory.getLogger(TransactionManager.class);

    private final DataSource dataSource;

    public TransactionManager(DataSource dataSource) {
        this.dataSource = Objects.requireNonNull(dataSource, "dataSource must not be null");
    }

    /**
     * Executes work inside a manual ACID transaction (autoCommit = false).
     * Commits on normal return; rolls back completely on any exception.
     */
    public <T> T executeInTransaction(TransactionCallback<T> callback) {
        return executeInTransaction(Connection.TRANSACTION_REPEATABLE_READ, callback);
    }

    /**
     * Executes work inside a manual ACID transaction with an explicit JDBC isolation level.
     */
    public <T> T executeInTransaction(int isolationLevel, TransactionCallback<T> callback) {
        Objects.requireNonNull(callback, "callback must not be null");

        Connection conn = null;
        boolean originalAutoCommit = true;
        int originalIsolation = Connection.TRANSACTION_REPEATABLE_READ;

        try {
            conn = dataSource.getConnection();
            originalAutoCommit = conn.getAutoCommit();
            originalIsolation = conn.getTransactionIsolation();

            if (originalIsolation != isolationLevel) {
                conn.setTransactionIsolation(isolationLevel);
            }
            conn.setAutoCommit(false);

            T result = callback.execute(conn);
            conn.commit();
            return result;
        } catch (SQLException ex) {
            rollbackQuietly(conn, ex);
            throw SqlExceptionTranslator.translate("Transaction", ex);
        } catch (RuntimeException ex) {
            rollbackQuietly(conn, ex);
            throw ex;
        } catch (Error err) {
            rollbackQuietly(conn, err);
            throw err;
        } finally {
            restoreAndClose(conn, originalAutoCommit, originalIsolation);
        }
    }

    /**
     * Executes a read-only database operation without opening a write transaction.
     */
    public <T> T executeReadOnly(TransactionCallback<T> callback) {
        Objects.requireNonNull(callback, "callback must not be null");

        try (Connection conn = dataSource.getConnection()) {
            boolean originalReadOnly = conn.isReadOnly();
            try {
                conn.setReadOnly(true);
                return callback.execute(conn);
            } finally {
                try {
                    conn.setReadOnly(originalReadOnly);
                } catch (SQLException ignored) {
                    // Best-effort reset before returning connection to pool
                }
            }
        } catch (SQLException ex) {
            throw SqlExceptionTranslator.translate("Read-only query", ex);
        }
    }

    /**
     * Wraps a sub-operation inside an existing active transaction using a JDBC Savepoint.
     * On failure, only work performed after the savepoint is rolled back, allowing the
     * outer transaction to recover and commit earlier/later valid work.
     */
    public <T> T executeWithSavepoint(Connection activeConnection, String savepointName, TransactionCallback<T> action) {
        Objects.requireNonNull(activeConnection, "activeConnection must not be null");
        Objects.requireNonNull(action, "action must not be null");

        Savepoint savepoint = null;
        try {
            if (activeConnection.getAutoCommit()) {
                throw new IllegalStateException("Savepoints require an active manual transaction (autoCommit=false).");
            }
            savepoint = activeConnection.setSavepoint(savepointName);
            T result = action.execute(activeConnection);
            activeConnection.releaseSavepoint(savepoint);
            return result;
        } catch (SQLException ex) {
            rollbackToSavepointQuietly(activeConnection, savepoint, savepointName, ex);
            throw SqlExceptionTranslator.translate("Savepoint[" + savepointName + "]", ex);
        } catch (RuntimeException ex) {
            rollbackToSavepointQuietly(activeConnection, savepoint, savepointName, ex);
            throw ex;
        }
    }

    private void rollbackQuietly(Connection conn, Throwable primaryFailure) {
        if (conn == null) {
            return;
        }
        try {
            conn.rollback();
            log.warn("Transaction rolled back due to: {}", primaryFailure.getMessage());
        } catch (SQLException rollbackEx) {
            primaryFailure.addSuppressed(rollbackEx);
            log.error("Failed to rollback transaction cleanly", rollbackEx);
        }
    }

    private void rollbackToSavepointQuietly(Connection conn, Savepoint sp, String name, Throwable primaryFailure) {
        if (conn == null || sp == null) {
            return;
        }
        try {
            conn.rollback(sp);
            log.warn("Rolled back partially to savepoint '{}' due to: {}", name, primaryFailure.getMessage());
        } catch (SQLException rollbackEx) {
            primaryFailure.addSuppressed(rollbackEx);
            log.error("Failed to rollback to savepoint '{}'", name, rollbackEx);
        }
    }

    private void restoreAndClose(Connection conn, boolean originalAutoCommit, int originalIsolation) {
        if (conn == null) {
            return;
        }
        try {
            if (conn.getAutoCommit() != originalAutoCommit) {
                conn.setAutoCommit(originalAutoCommit);
            }
            if (conn.getTransactionIsolation() != originalIsolation) {
                conn.setTransactionIsolation(originalIsolation);
            }
        } catch (SQLException ex) {
            log.warn("Failed to restore connection state before returning to pool: {}", ex.getMessage());
        } finally {
            try {
                conn.close();
            } catch (SQLException ex) {
                log.warn("Failed to close/return pooled connection: {}", ex.getMessage());
            }
        }
    }
}