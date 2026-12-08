package io.github.biswajitsarkarsystems.workforce.dao;

import io.github.biswajitsarkarsystems.workforce.model.SalaryRecord;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface SalaryDao {

    SalaryRecord insert(Connection conn, SalaryRecord record) throws SQLException;

    int batchInsert(Connection conn, List<SalaryRecord> records) throws SQLException;

    Optional<SalaryRecord> findByEmployeeAndPeriod(Connection conn, long employeeId, int year, int month) throws SQLException;

    List<SalaryRecord> findByPeriod(Connection conn, int year, int month) throws SQLException;

    List<SalaryRecord> findByEmployeeId(Connection conn, long employeeId) throws SQLException;

    boolean markAsPaid(Connection conn, long salaryId, LocalDate paidOn) throws SQLException;

    int markPeriodAsPaid(Connection conn, int year, int month, LocalDate paidOn) throws SQLException;
}