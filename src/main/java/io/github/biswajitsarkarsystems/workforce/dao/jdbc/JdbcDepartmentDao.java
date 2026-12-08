package io.github.biswajitsarkarsystems.workforce.dao.jdbc;

import io.github.biswajitsarkarsystems.workforce.dao.DepartmentDao;
import io.github.biswajitsarkarsystems.workforce.model.Department;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class JdbcDepartmentDao implements DepartmentDao {

    private static final String BASE_SELECT = """
            SELECT department_id, dept_code, dept_name, location,
                   annual_budget, head_employee_id, created_at, updated_at
            FROM departments
            """;

    private static final String INSERT_SQL = """
            INSERT INTO departments (dept_code, dept_name, location, annual_budget, head_employee_id)
            VALUES (?, ?, ?, ?, ?)
            """;

    private static final String UPDATE_SQL = """
            UPDATE departments
            SET dept_code = ?, dept_name = ?, location = ?, annual_budget = ?, head_employee_id = ?
            WHERE department_id = ?
            """;

    private static final String UPDATE_HEAD_SQL = """
            UPDATE departments
            SET head_employee_id = ?
            WHERE department_id = ?
            """;

    private static final String DELETE_SQL = "DELETE FROM departments WHERE department_id = ?";

    @Override
    public Department insert(Connection conn, Department department) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(INSERT_SQL, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, department.getDeptCode());
            ps.setString(2, department.getDeptName());
            ps.setString(3, department.getLocation());
            ps.setBigDecimal(4, department.getAnnualBudget());
            setNullableLong(ps, 5, department.getHeadEmployeeId());

            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    department.setDepartmentId(keys.getLong(1));
                }
            }
            return department;
        }
    }

    @Override
    public Optional<Department> findById(Connection conn, long departmentId) throws SQLException {
        String sql = BASE_SELECT + " WHERE department_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, departmentId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
            }
        }
    }

    @Override
    public Optional<Department> findByCode(Connection conn, String deptCode) throws SQLException {
        String sql = BASE_SELECT + " WHERE dept_code = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, deptCode);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
            }
        }
    }

    @Override
    public List<Department> findAll(Connection conn) throws SQLException {
        String sql = BASE_SELECT + " ORDER BY dept_code ASC";
        List<Department> departments = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                departments.add(mapRow(rs));
            }
        }
        return departments;
    }

    @Override
    public boolean update(Connection conn, Department department) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(UPDATE_SQL)) {
            ps.setString(1, department.getDeptCode());
            ps.setString(2, department.getDeptName());
            ps.setString(3, department.getLocation());
            ps.setBigDecimal(4, department.getAnnualBudget());
            setNullableLong(ps, 5, department.getHeadEmployeeId());
            ps.setLong(6, department.getDepartmentId());
            return ps.executeUpdate() > 0;
        }
    }

    @Override
    public boolean updateHeadEmployee(Connection conn, long departmentId, Long headEmployeeId) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(UPDATE_HEAD_SQL)) {
            setNullableLong(ps, 1, headEmployeeId);
            ps.setLong(2, departmentId);
            return ps.executeUpdate() > 0;
        }
    }

    @Override
    public boolean deleteById(Connection conn, long departmentId) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(DELETE_SQL)) {
            ps.setLong(1, departmentId);
            return ps.executeUpdate() > 0;
        }
    }

    private static Department mapRow(ResultSet rs) throws SQLException {
        Department d = new Department();
        d.setDepartmentId(rs.getLong("department_id"));
        d.setDeptCode(rs.getString("dept_code"));
        d.setDeptName(rs.getString("dept_name"));
        d.setLocation(rs.getString("location"));
        d.setAnnualBudget(rs.getBigDecimal("annual_budget"));
        d.setHeadEmployeeId(getNullableLong(rs, "head_employee_id"));
        Timestamp created = rs.getTimestamp("created_at");
        Timestamp updated = rs.getTimestamp("updated_at");
        d.setCreatedAt(created != null ? created.toLocalDateTime() : null);
        d.setUpdatedAt(updated != null ? updated.toLocalDateTime() : null);
        return d;
    }

    private static void setNullableLong(PreparedStatement ps, int index, Long value) throws SQLException {
        if (value == null) {
            ps.setNull(index, Types.BIGINT);
        } else {
            ps.setLong(index, value);
        }
    }

    private static Long getNullableLong(ResultSet rs, String column) throws SQLException {
        long val = rs.getLong(column);
        return rs.wasNull() ? null : val;
    }
}