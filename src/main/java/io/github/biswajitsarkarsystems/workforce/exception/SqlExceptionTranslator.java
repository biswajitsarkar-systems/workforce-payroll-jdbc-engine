package io.github.biswajitsarkarsystems.workforce.exception;

import java.sql.SQLException;

public final class SqlExceptionTranslator {

    private static final int MYSQL_DUPLICATE_ENTRY = 1062;
    private static final int MYSQL_FK_DELETE_RESTRICT = 1451;
    private static final int MYSQL_FK_PARENT_MISSING = 1452;
    private static final int MYSQL_TRIGGER_SIGNAL = 1644;
    private static final int MYSQL_CHECK_CONSTRAINT_VIOLATED = 3819;

    private SqlExceptionTranslator() {
    }

    public static RuntimeException translate(String operation, SQLException ex) {
        int code = ex.getErrorCode();
        String state = ex.getSQLState();
        String detail = operation + " failed: " + ex.getMessage();

        if (code == MYSQL_DUPLICATE_ENTRY) {
            return new DuplicateRecordException(detail, state, code, ex);
        }
        if (code == MYSQL_FK_DELETE_RESTRICT || code == MYSQL_FK_PARENT_MISSING) {
            return new ReferentialIntegrityException(detail, state, code, ex);
        }
        if (code == MYSQL_CHECK_CONSTRAINT_VIOLATED
                || code == MYSQL_TRIGGER_SIGNAL
                || "45000".equals(state)) {
            return new ValidationException(detail, ex);
        }
        return new DatabaseException(detail, state, code, ex);
    }
}