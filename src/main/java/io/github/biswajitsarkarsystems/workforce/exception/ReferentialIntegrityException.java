package io.github.biswajitsarkarsystems.workforce.exception;

public class ReferentialIntegrityException extends DatabaseException {
    public ReferentialIntegrityException(String message, String sqlState, int vendorCode, Throwable cause) {
        super(message, sqlState, vendorCode, cause);
    }
}