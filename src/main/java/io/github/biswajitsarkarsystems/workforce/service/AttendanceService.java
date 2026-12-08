package io.github.biswajitsarkarsystems.workforce.service;

import io.github.biswajitsarkarsystems.workforce.dao.AttendanceDao;
import io.github.biswajitsarkarsystems.workforce.model.AttendanceRecord;
import io.github.biswajitsarkarsystems.workforce.model.report.BatchIngestResult;
import io.github.biswajitsarkarsystems.workforce.tx.TransactionManager;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public class AttendanceService {

    private final TransactionManager txManager;
    private final AttendanceDao attendanceDao;

    public AttendanceService(TransactionManager txManager, AttendanceDao attendanceDao) {
        this.txManager = Objects.requireNonNull(txManager);
        this.attendanceDao = Objects.requireNonNull(attendanceDao);
    }

    public AttendanceRecord recordAttendance(AttendanceRecord record) {
        return txManager.executeInTransaction(conn -> attendanceDao.insert(conn, record));
    }

    /**
     * All-or-nothing JDBC PreparedStatement batch ingestion.
     * If any record violates UNIQUE/FK/CHECK constraints, the entire batch rolls back.
     */
    public int batchIngestAtomic(List<AttendanceRecord> records) {
        if (records == null || records.isEmpty()) {
            return 0;
        }
        return txManager.executeInTransaction(conn -> attendanceDao.batchInsert(conn, records));
    }

    /**
     * Fault-tolerant bulk ingestion using JDBC Savepoints inside a single transaction.
     * Invalid records roll back only to their individual savepoint, allowing all valid
     * rows in the same transaction to commit cleanly.
     */
    public BatchIngestResult batchIngestWithSavepointRecovery(List<AttendanceRecord> records) {
        if (records == null || records.isEmpty()) {
            return new BatchIngestResult(0, 0, 0, List.of());
        }

        return txManager.executeInTransaction(conn -> {
            int succeeded = 0;
            List<String> failures = new ArrayList<>();

            for (int i = 0; i < records.size(); i++) {
                AttendanceRecord rec = records.get(i);
                String spName = "sp_attendance_" + i;
                try {
                    txManager.executeWithSavepoint(conn, spName, c -> attendanceDao.insert(c, rec));
                    succeeded++;
                } catch (RuntimeException ex) {
                    failures.add(String.format(
                            "Row #%d (empId=%s, date=%s): %s",
                            i + 1, rec.getEmployeeId(), rec.getWorkDate(), ex.getMessage()
                    ));
                }
            }

            return new BatchIngestResult(records.size(), succeeded, failures.size(), List.copyOf(failures));
        });
    }

    public List<AttendanceRecord> getEmployeeMonthlyAttendance(long employeeId, int year, int month) {
        return txManager.executeReadOnly(conn -> attendanceDao.findByEmployeeAndMonth(conn, employeeId, year, month));
    }

    public List<AttendanceRecord> getAttendanceByDate(LocalDate workDate) {
        return txManager.executeReadOnly(conn -> attendanceDao.findByDate(conn, workDate));
    }
}