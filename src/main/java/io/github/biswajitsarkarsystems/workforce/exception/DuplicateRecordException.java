package io.github.biswajitsarkarsystems.workforce.exception;

public class DuplicateRecordException extends DatabaseException {
    public DuplicateRecordException(String message, String sqlState, int vendorCode, Throwable cause) {
        super(message, sqlState, vendorCode, cause);
    }
}