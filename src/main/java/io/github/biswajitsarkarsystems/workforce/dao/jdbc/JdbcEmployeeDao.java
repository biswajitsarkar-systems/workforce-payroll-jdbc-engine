package io.github.biswajitsarkarsystems.workforce.dao.jdbc;

import io.github.biswajitsarkarsystems.workforce.dao.EmployeeDao;
import io.github.biswajitsarkarsystems.workforce.model.Employee;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class JdbcEmployeeDao implements EmployeeDao {

    private static final String BASE_SELECT = """
            SELECT employee_id, emp_code, first_name, last_name, email,
                   job_title, hire_date, employment_status, base_monthly_salary,
                   department_id, manager_id, created_at, updated_at
            FROM employees
            """;

    private static final String INSERT_SQL = """
            INSERT INTO employees (
                emp_code, first_name, last_name, email, job_title,
                hire_date, employment_status, base_monthly_salary, department_id, manager_id
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """;

    private static final String UPDATE_SQL = """
            UPDATE employees
            SET emp_code = ?, first_name = ?, last_name = ?, email = ?, job_title = ?,
                hire_date = ?, employment_status = ?, base_monthly_salary = ?,
                department_id = ?, manager_id = ?
            WHERE employee_id = ?
            """;

    private static final String UPDATE_TRANSFER_SQL = """
            UPDATE employees
            SET department_id = ?, manager_id = ?
            WHERE employee_id = ?
            """;

    private static final String UPDATE_STATUS_SQL = """
            UPDATE employees
            SET employment_status = ?
            WHERE employee_id = ?
            """;

    private static final String DELETE_SQL = "DELETE FROM employees WHERE employee_id = ?";

    @Override
    public Employee insert(Connection conn, Employee employee) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(INSERT_SQL, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, employee.getEmpCode());
            ps.setString(2, employee.getFirstName());
            ps.setString(3, employee.getLastName());
            ps.setString(4, employee.getEmail());
            ps.setString(5, employee.getJobTitle());
            ps.setDate(6, Date.valueOf(employee.getHireDate()));
            ps.setString(7, employee.getEmploymentStatus().name());
            ps.setBigDecimal(8, employee.getBaseMonthlySalary());
            ps.setLong(9, employee.getDepartmentId());
            setNullableLong(ps, 10, employee.getManagerId());

            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    employee.setEmployeeId(keys.getLong(1));
                }
            }
            return employee;
        }
    }

    @Override
    public Optional<Employee> findById(Connection conn, long employeeId) throws SQLException {
        String sql = BASE_SELECT + " WHERE employee_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, employeeId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
            }
        }
    }

    @Override
    public Optional<Employee> findByCode(Connection conn, String empCode) throws SQLException {
        String sql = BASE_SELECT + " WHERE emp_code = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, empCode);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
            }
        }
    }

    @Override
    public List<Employee> findAll(Connection conn) throws SQLException {
        String sql = BASE_SELECT + " ORDER BY emp_code ASC";
        List<Employee> employees = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                employees.add(mapRow(rs));
            }
        }
        return employees;
    }

    @Override
    public List<Employee> findAllActive(Connection conn) throws SQLException {
        String sql = BASE_SELECT + " WHERE employment_status = 'ACTIVE' ORDER BY employee_id ASC";
        List<Employee> employees = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                employees.add(mapRow(rs));
            }
        }
        return employees;
    }

    @Override
    public List<Employee> findByDepartmentId(Connection conn, long departmentId) throws SQLException {
        String sql = BASE_SELECT + " WHERE department_id = ? ORDER BY emp_code ASC";
        List<Employee> employees = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, departmentId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    employees.add(mapRow(rs));
                }
            }
        }
        return employees;
    }

    @Override
    public boolean update(Connection conn, Employee employee) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(UPDATE_SQL)) {
            ps.setString(1, employee.getEmpCode());
            ps.setString(2, employee.getFirstName());
            ps.setString(3, employee.getLastName());
            ps.setString(4, employee.getEmail());
            ps.setString(5, employee.getJobTitle());
            ps.setDate(6, Date.valueOf(employee.getHireDate()));
            ps.setString(7, employee.getEmploymentStatus().name());
            ps.setBigDecimal(8, employee.getBaseMonthlySalary());
            ps.setLong(9, employee.getDepartmentId());
            setNullableLong(ps, 10, employee.getManagerId());
            ps.setLong(11, employee.getEmployeeId());
            return ps.executeUpdate() > 0;
        }
    }

    @Override
    public boolean updateDepartmentAndManager(Connection conn, long employeeId, long newDepartmentId, Long newManagerId) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(UPDATE_TRANSFER_SQL)) {
            ps.setLong(1, newDepartmentId);
            setNullableLong(ps, 2, newManagerId);
            ps.setLong(3, employeeId);
            return ps.executeUpdate() > 0;
        }
    }

    @Override
    public boolean updateStatus(Connection conn, long employeeId, Employee.EmploymentStatus status) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(UPDATE_STATUS_SQL)) {
            ps.setString(1, status.name());
            ps.setLong(2, employeeId);
            return ps.executeUpdate() > 0;
        }
    }

    @Override
    public boolean deleteById(Connection conn, long employeeId) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(DELETE_SQL)) {
            ps.setLong(1, employeeId);
            return ps.executeUpdate() > 0;
        }
    }

    private static Employee mapRow(ResultSet rs) throws SQLException {
        Employee e = new Employee();
        e.setEmployeeId(rs.getLong("employee_id"));
        e.setEmpCode(rs.getString("emp_code"));
        e.setFirstName(rs.getString("first_name"));
        e.setLastName(rs.getString("last_name"));
        e.setEmail(rs.getString("email"));
        e.setJobTitle(rs.getString("job_title"));
        Date hire = rs.getDate("hire_date");
        e.setHireDate(hire != null ? hire.toLocalDate() : null);
        e.setEmploymentStatus(Employee.EmploymentStatus.valueOf(rs.getString("employment_status")));
        e.setBaseMonthlySalary(rs.getBigDecimal("base_monthly_salary"));
        e.setDepartmentId(rs.getLong("department_id"));
        e.setManagerId(getNullableLong(rs, "manager_id"));
        Timestamp created = rs.getTimestamp("created_at");
        Timestamp updated = rs.getTimestamp("updated_at");
        e.setCreatedAt(created != null ? created.toLocalDateTime() : null);
        e.setUpdatedAt(updated != null ? updated.toLocalDateTime() : null);
        return e;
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