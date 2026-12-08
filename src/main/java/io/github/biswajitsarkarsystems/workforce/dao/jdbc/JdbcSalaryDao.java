package io.github.biswajitsarkarsystems.workforce.dao.jdbc;

import io.github.biswajitsarkarsystems.workforce.dao.SalaryDao;
import io.github.biswajitsarkarsystems.workforce.model.SalaryRecord;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class JdbcSalaryDao implements SalaryDao {

    private static final int BATCH_CHUNK_SIZE = 500;

    private static final String BASE_SELECT = """
            SELECT salary_id, employee_id, pay_year, pay_month,
                   base_salary, allowances, bonus, deductions, net_salary,
                   payment_status, paid_on, created_at
            FROM salary_records
            """;

    private static final String INSERT_SQL = """
            INSERT INTO salary_records (
                employee_id, pay_year, pay_month,
                base_salary, allowances, bonus, deductions,
                payment_status, paid_on
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
            """;

    private static final String MARK_PAID_SQL = """
            UPDATE salary_records
            SET payment_status = 'PAID', paid_on = ?
            WHERE salary_id = ?
            """;

    private static final String MARK_PERIOD_PAID_SQL = """
            UPDATE salary_records
            SET payment_status = 'PAID', paid_on = ?
            WHERE pay_year = ? AND pay_month = ? AND payment_status <> 'PAID'
            """;

    @Override
    public SalaryRecord insert(Connection conn, SalaryRecord record) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(INSERT_SQL, Statement.RETURN_GENERATED_KEYS)) {
            bindInsertParams(ps, record);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    record.setSalaryId(keys.getLong(1));
                }
            }
            record.setNetSalary(
                    record.getBaseSalary()
                            .add(record.getAllowances())
                            .add(record.getBonus())
                            .subtract(record.getDeductions())
            );
            return record;
        }
    }

    @Override
    public int batchInsert(Connection conn, List<SalaryRecord> records) throws SQLException {
        if (records == null || records.isEmpty()) {
            return 0;
        }

        int totalInserted = 0;
        try (PreparedStatement ps = conn.prepareStatement(INSERT_SQL)) {
            int buffered = 0;
            for (SalaryRecord record : records) {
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
    public Optional<SalaryRecord> findByEmployeeAndPeriod(Connection conn, long employeeId, int year, int month) throws SQLException {
        String sql = BASE_SELECT + " WHERE employee_id = ? AND pay_year = ? AND pay_month = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, employeeId);
            ps.setInt(2, year);
            ps.setInt(3, month);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
            }
        }
    }

    @Override
    public List<SalaryRecord> findByPeriod(Connection conn, int year, int month) throws SQLException {
        String sql = BASE_SELECT + " WHERE pay_year = ? AND pay_month = ? ORDER BY employee_id ASC";
        List<SalaryRecord> results = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, year);
            ps.setInt(2, month);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    results.add(mapRow(rs));
                }
            }
        }
        return results;
    }

    @Override
    public List<SalaryRecord> findByEmployeeId(Connection conn, long employeeId) throws SQLException {
        String sql = BASE_SELECT + " WHERE employee_id = ? ORDER BY pay_year DESC, pay_month DESC";
        List<SalaryRecord> results = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, employeeId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    results.add(mapRow(rs));
                }
            }
        }
        return results;
    }

    @Override
    public boolean markAsPaid(Connection conn, long salaryId, LocalDate paidOn) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(MARK_PAID_SQL)) {
            ps.setDate(1, Date.valueOf(paidOn));
            ps.setLong(2, salaryId);
            return ps.executeUpdate() > 0;
        }
    }

    @Override
    public int markPeriodAsPaid(Connection conn, int year, int month, LocalDate paidOn) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(MARK_PERIOD_PAID_SQL)) {
            ps.setDate(1, Date.valueOf(paidOn));
            ps.setInt(2, year);
            ps.setInt(3, month);
            return ps.executeUpdate();
        }
    }

    private static void bindInsertParams(PreparedStatement ps, SalaryRecord record) throws SQLException {
        ps.setLong(1, record.getEmployeeId());
        ps.setInt(2, record.getPayYear());
        ps.setInt(3, record.getPayMonth());
        ps.setBigDecimal(4, record.getBaseSalary());
        ps.setBigDecimal(5, record.getAllowances());
        ps.setBigDecimal(6, record.getBonus());
        ps.setBigDecimal(7, record.getDeductions());
        ps.setString(8, record.getPaymentStatus().name());
        if (record.getPaidOn() == null) {
            ps.setNull(9, Types.DATE);
        } else {
            ps.setDate(9, Date.valueOf(record.getPaidOn()));
        }
    }

    private static SalaryRecord mapRow(ResultSet rs) throws SQLException {
        SalaryRecord s = new SalaryRecord();
        s.setSalaryId(rs.getLong("salary_id"));
        s.setEmployeeId(rs.getLong("employee_id"));
        s.setPayYear(rs.getInt("pay_year"));
        s.setPayMonth(rs.getInt("pay_month"));
        s.setBaseSalary(rs.getBigDecimal("base_salary"));
        s.setAllowances(rs.getBigDecimal("allowances"));
        s.setBonus(rs.getBigDecimal("bonus"));
        s.setDeductions(rs.getBigDecimal("deductions"));
        s.setNetSalary(rs.getBigDecimal("net_salary"));
        s.setPaymentStatus(SalaryRecord.PaymentStatus.valueOf(rs.getString("payment_status")));
        Date paidOn = rs.getDate("paid_on");
        s.setPaidOn(paidOn != null ? paidOn.toLocalDate() : null);
        Timestamp created = rs.getTimestamp("created_at");
        s.setCreatedAt(created != null ? created.toLocalDateTime() : null);
        return s;
    }

    private static int countAffected(int[] counts) {
        int total = 0;
        for (int c : counts) {
            if (c >= 0) {
                total += c;
            } else if (c == Statement.SUCCESS_NO_INFO) {
                total += 1;
            }
        }
        return total;
    }
}