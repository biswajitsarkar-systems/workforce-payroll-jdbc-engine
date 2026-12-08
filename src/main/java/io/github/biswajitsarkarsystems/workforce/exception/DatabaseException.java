package io.github.biswajitsarkarsystems.workforce.exception;

public class DatabaseException extends RuntimeException {
    private final String sqlState;
    private final int vendorCode;

    public DatabaseException(String message, Throwable cause) {
        super(message, cause);
        this.sqlState = null;
        this.vendorCode = 0;
    }

    public DatabaseException(String message, String sqlState, int vendorCode, Throwable cause) {
        super(message, cause);
        this.sqlState = sqlState;
        this.vendorCode = vendorCode;
    }

    public String getSqlState() {
        return sqlState;
    }

    public int getVendorCode() {
        return vendorCode;
    }
}