package io.github.biswajitsarkarsystems.workforce.dao;

import io.github.biswajitsarkarsystems.workforce.model.AttendanceRecord;
import io.github.biswajitsarkarsystems.workforce.model.report.MonthlyAttendanceSummary;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public interface AttendanceDao {

    AttendanceRecord insert(Connection conn, AttendanceRecord record) throws SQLException;

    int batchInsert(Connection conn, List<AttendanceRecord> records) throws SQLException;

    List<AttendanceRecord> findByEmployeeAndMonth(Connection conn, long employeeId, int year, int month) throws SQLException;

    List<AttendanceRecord> findByDate(Connection conn, LocalDate workDate) throws SQLException;

    Map<Long, MonthlyAttendanceSummary> summarizeMonthlyAttendance(Connection conn, int year, int month) throws SQLException;
}