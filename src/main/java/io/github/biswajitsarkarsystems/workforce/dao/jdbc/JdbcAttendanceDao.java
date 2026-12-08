package io.github.biswajitsarkarsystems.workforce.dao.jdbc;

import io.github.biswajitsarkarsystems.workforce.dao.AttendanceDao;
import io.github.biswajitsarkarsystems.workforce.model.AttendanceRecord;
import io.github.biswajitsarkarsystems.workforce.model.report.MonthlyAttendanceSummary;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Time;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class JdbcAttendanceDao implements AttendanceDao {

    private static final int BATCH_CHUNK_SIZE = 500;

    private static final String BASE_SELECT = """
            SELECT attendance_id, employee_id, work_date, status,
                   check_in_time, check_out_time, hours_worked, remarks, created_at
            FROM attendance
            """;

    private static final String INSERT_SQL = """
            INSERT INTO attendance (
                employee_id, work_date, status, check_in_time, check_out_time, hours_worked, remarks
            ) VALUES (?, ?, ?, ?, ?, ?, ?)
            """;

    private static final String MONTHLY_SUMMARY_SQL = """
            SELECT
                employee_id,
                COUNT(attendance_id) AS logged_days,
                SUM(CASE WHEN status IN ('PRESENT', 'REMOTE') THEN 1 ELSE 0 END) AS full_present_days,
                SUM(CASE WHEN status = 'HALF_DAY' THEN 1 ELSE 0 END) AS half_days,
                SUM(CASE WHEN status = 'ABSENT' THEN 1 ELSE 0 END) AS absent_days,
                SUM(CASE WHEN status = 'LEAVE' THEN 1 ELSE 0 END) AS leave_days
            FROM attendance
            WHERE work_date >= ? AND work_date < ?
            GROUP BY employee_id
            """;

    @Override
    public AttendanceRecord insert(Connection conn, AttendanceRecord record) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(INSERT_SQL, Statement.RETURN_GENERATED_KEYS)) {
            bindInsertParams(ps, record);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    record.setAttendanceId(keys.getLong(1));
                }
            }
            return record;
        }
    }

    @Override
    public int batchInsert(Connection conn, List<AttendanceRecord> records) throws SQLException {
        if (records == null || records.isEmpty()) {
            return 0;
        }

        int totalInserted = 0;
        try (PreparedStatement ps = conn.prepareStatement(INSERT_SQL)) {
            int buffered = 0;
            for (AttendanceRecord record : records) {
                bindInsertParams(ps, record);
                ps.addBatch();
                buffered++;

                if (buffered == BATCH_CHUNK_SIZE) {
                    totalInserted += countAffected(ps.executeBatch());
                    buffered = 0;
                }
            }
            if (buffered > 0) {
                totalInserted += countAffected(ps.executeBatch());
            }
        }
        return totalInserted;
    }

    @Override
    public List<AttendanceRecord> findByEmployeeAndMonth(Connection conn, long employeeId, int year, int month) throws SQLException {
        LocalDate start = LocalDate.of(year, month, 1);
        LocalDate endExclusive = start.plusMonths(1);
        String sql = BASE_SELECT + " WHERE employee_id = ? AND work_date >= ? AND work_date < ? ORDER BY work_date ASC";

        List<AttendanceRecord> results = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, employeeId);
            ps.setDate(2, Date.valueOf(start));
            ps.setDate(3, Date.valueOf(endExclusive));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    results.add(mapRow(rs));
                }
            }
        }
        return results;
    }

    @Override
    public List<AttendanceRecord> findByDate(Connection conn, LocalDate workDate) throws SQLException {
        String sql = BASE_SELECT + " WHERE work_date = ? ORDER BY employee_id ASC";
        List<AttendanceRecord> results = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setDate(1, Date.valueOf(workDate));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    results.add(mapRow(rs));
                }
            }
        }
        return results;
    }

    @Override
    public Map<Long, MonthlyAttendanceSummary> summarizeMonthlyAttendance(Connection conn, int year, int month) throws SQLException {
        LocalDate start = LocalDate.of(year, month, 1);
        LocalDate endExclusive = start.plusMonths(1);

        Map<Long, MonthlyAttendanceSummary> summaries = new HashMap<>();
        try (PreparedStatement ps = conn.prepareStatement(MONTHLY_SUMMARY_SQL)) {
            ps.setDate(1, Date.valueOf(start));
            ps.setDate(2, Date.valueOf(endExclusive));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    long empId = rs.getLong("employee_id");
                    summaries.put(empId, new MonthlyAttendanceSummary(
                            empId,
                            rs.getInt("logged_days"),
                            rs.getInt("full_present_days"),
                            rs.getInt("half_days"),
                            rs.getInt("absent_days"),
                            rs.getInt("leave_days")
                    ));
                }
            }
        }
        return summaries;
    }

    private static void bindInsertParams(PreparedStatement ps, AttendanceRecord record) throws SQLException {
        ps.setLong(1, record.getEmployeeId());
        ps.setDate(2, Date.valueOf(record.getWorkDate()));
        ps.setString(3, record.getStatus().name());
        setNullableTime(ps, 4, record.getCheckInTime());
        setNullableTime(ps, 5, record.getCheckOutTime());
        ps.setBigDecimal(6, record.getHoursWorked());
        if (record.getRemarks() == null) {
            ps.setNull(7, Types.VARCHAR);
        } else {
            ps.setString(7, record.getRemarks());
        }
    }

    private static AttendanceRecord mapRow(ResultSet rs) throws SQLException {
        AttendanceRecord a = new AttendanceRecord();
        a.setAttendanceId(rs.getLong("attendance_id"));
        a.setEmployeeId(rs.getLong("employee_id"));
        a.setWorkDate(rs.getDate("work_date").toLocalDate());
        a.setStatus(AttendanceRecord.AttendanceStatus.valueOf(rs.getString("status")));
        Time inTime = rs.getTime("check_in_time");
        Time outTime = rs.getTime("check_out_time");
        a.setCheckInTime(inTime != null ? inTime.toLocalTime() : null);
        a.setCheckOutTime(outTime != null ? outTime.toLocalTime() : null);
        a.setHoursWorked(rs.getBigDecimal("hours_worked"));
        a.setRemarks(rs.getString("remarks"));
        Timestamp created = rs.getTimestamp("created_at");
        a.setCreatedAt(created != null ? created.toLocalDateTime() : null);
        return a;
    }

    private static void setNullableTime(PreparedStatement ps, int index, LocalTime value) throws SQLException {
        if (value == null) {
            ps.setNull(index, Types.TIME);
        } else {
            ps.setTime(index, Time.valueOf(value));
        }
    }

    private static int countAffected(int[] counts) {
        int total = 0;
        for (int c : counts) {
            if (c >= 0) {
                total += c;
            } else if (c == Statement.SUCCESS_NO_INFO) {
                // MySQL rewriteBatchedStatements=true returns SUCCESS_NO_INFO (-2) per rewritten row
                total += 1;
            }
        }
        return total;
    }
}