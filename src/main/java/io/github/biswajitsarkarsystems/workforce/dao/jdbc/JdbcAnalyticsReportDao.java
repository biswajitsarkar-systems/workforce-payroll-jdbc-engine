package io.github.biswajitsarkarsystems.workforce.dao.jdbc;

import io.github.biswajitsarkarsystems.workforce.dao.AnalyticsReportDao;
import io.github.biswajitsarkarsystems.workforce.model.report.AttendanceDeductionReport;
import io.github.biswajitsarkarsystems.workforce.model.report.DepartmentPayrollSummary;
import io.github.biswajitsarkarsystems.workforce.model.report.OrgHierarchyNode;
import io.github.biswajitsarkarsystems.workforce.model.report.TopEarnerReport;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class JdbcAnalyticsReportDao implements AnalyticsReportDao {

    private static final String DEPT_PAYROLL_SUMMARY_SQL = """
            SELECT
                d.dept_code,
                d.dept_name,
                COALESCE(CONCAT(h.first_name, ' ', h.last_name), 'VACANT') AS department_head,
                COUNT(DISTINCT e.employee_id)                              AS headcount,
                COALESCE(SUM(s.base_salary + s.allowances + s.bonus), 0.00) AS total_gross_payroll,
                COALESCE(SUM(s.deductions), 0.00)                          AS total_deductions,
                COALESCE(SUM(s.net_salary), 0.00)                          AS total_net_payroll,
                d.annual_budget,
                COALESCE(
                    ROUND((COALESCE(SUM(s.net_salary), 0.00) * 12 / NULLIF(d.annual_budget, 0)) * 100, 2),
                    0.00
                ) AS annualized_budget_utilization_pct
            FROM departments d
            LEFT JOIN employees h
                ON d.head_employee_id = h.employee_id
            LEFT JOIN employees e
                ON d.department_id = e.department_id
               AND e.employment_status = 'ACTIVE'
            LEFT JOIN salary_records s
                ON e.employee_id = s.employee_id
               AND s.pay_year = ?
               AND s.pay_month = ?
            GROUP BY d.department_id, d.dept_code, d.dept_name, h.first_name, h.last_name, d.annual_budget
            ORDER BY total_net_payroll DESC, d.dept_code ASC
            """;

    private static final String ATTENDANCE_VS_DEDUCTION_SQL = """
            SELECT
                e.emp_code,
                CONCAT(e.first_name, ' ', e.last_name) AS employee_name,
                d.dept_code,
                COUNT(a.attendance_id)                 AS logged_days,
                SUM(CASE WHEN a.status IN ('PRESENT', 'REMOTE') THEN 1 ELSE 0 END) AS full_present_days,
                SUM(CASE WHEN a.status = 'HALF_DAY' THEN 1 ELSE 0 END)             AS half_days,
                SUM(CASE WHEN a.status = 'ABSENT' THEN 1 ELSE 0 END)               AS absent_days,
                ROUND(
                    CASE
                        WHEN COUNT(a.attendance_id) = 0 THEN 0.00
                        ELSE (
                            (SUM(CASE WHEN a.status IN ('PRESENT', 'REMOTE') THEN 1.0
                                      WHEN a.status = 'HALF_DAY' THEN 0.5
                                      ELSE 0.0 END) / COUNT(a.attendance_id)) * 100
                        )
                    END,
                    2
                ) AS attendance_pct,
                COALESCE(s.deductions, 0.00)           AS salary_deductions,
                COALESCE(s.net_salary, 0.00)           AS net_salary
            FROM employees e
            INNER JOIN departments d
                ON e.department_id = d.department_id
            LEFT JOIN attendance a
                ON e.employee_id = a.employee_id
               AND a.work_date >= ?
               AND a.work_date <  ?
            LEFT JOIN salary_records s
                ON e.employee_id = s.employee_id
               AND s.pay_year = ?
               AND s.pay_month = ?
            GROUP BY e.employee_id, e.emp_code, e.first_name, e.last_name, d.dept_code, s.deductions, s.net_salary
            ORDER BY attendance_pct ASC, salary_deductions DESC, e.emp_code ASC
            """;

    private static final String TOP_EARNERS_SQL = """
            WITH ranked_payroll AS (
                SELECT
                    d.dept_code,
                    d.dept_name,
                    e.emp_code,
                    CONCAT(e.first_name, ' ', e.last_name) AS employee_name,
                    e.job_title,
                    s.net_salary,
                    ROUND(AVG(s.net_salary) OVER (PARTITION BY d.department_id), 2) AS dept_avg_net,
                    DENSE_RANK() OVER (PARTITION BY d.department_id ORDER BY s.net_salary DESC) AS dept_rank
                FROM salary_records s
                INNER JOIN employees e
                    ON s.employee_id = e.employee_id
                INNER JOIN departments d
                    ON e.department_id = d.department_id
                WHERE s.pay_year = ?
                  AND s.pay_month = ?
            )
            SELECT
                dept_code,
                dept_name,
                dept_rank,
                emp_code,
                employee_name,
                job_title,
                net_salary,
                dept_avg_net,
                ROUND(net_salary - dept_avg_net, 2) AS variance_from_dept_avg
            FROM ranked_payroll
            WHERE dept_rank <= ?
            ORDER BY dept_code ASC, dept_rank ASC, emp_code ASC
            """;

    private static final String ORG_HIERARCHY_SQL = """
            SELECT
                e.emp_code,
                CONCAT(e.first_name, ' ', e.last_name) AS employee_name,
                e.job_title,
                d.dept_name,
                COALESCE(m.emp_code, 'TOP-LEVEL')      AS manager_code,
                COALESCE(CONCAT(m.first_name, ' ', m.last_name), 'Board / Executive') AS manager_name,
                CASE WHEN d.head_employee_id = e.employee_id THEN 1 ELSE 0 END AS is_dept_head
            FROM employees e
            INNER JOIN departments d
                ON e.department_id = d.department_id
            LEFT JOIN employees m
                ON e.manager_id = m.employee_id
            ORDER BY (e.manager_id IS NOT NULL), d.dept_code, e.emp_code
            """;

    @Override
    public List<DepartmentPayrollSummary> getDepartmentPayrollSummary(Connection conn, int year, int month) throws SQLException {
        List<DepartmentPayrollSummary> results = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(DEPT_PAYROLL_SUMMARY_SQL)) {
            ps.setInt(1, year);
            ps.setInt(2, month);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    results.add(new DepartmentPayrollSummary(
                            rs.getString("dept_code"),
                            rs.getString("dept_name"),
                            rs.getString("department_head"),
                            rs.getInt("headcount"),
                            nonNull(rs.getBigDecimal("total_gross_payroll")),
                            nonNull(rs.getBigDecimal("total_deductions")),
                            nonNull(rs.getBigDecimal("total_net_payroll")),
                            nonNull(rs.getBigDecimal("annual_budget")),
                            nonNull(rs.getBigDecimal("annualized_budget_utilization_pct"))
                    ));
                }
            }
        }
        return results;
    }

    @Override
    public List<AttendanceDeductionReport> getAttendanceVsDeductionReport(Connection conn, int year, int month) throws SQLException {
        LocalDate start = LocalDate.of(year, month, 1);
        LocalDate endExclusive = start.plusMonths(1);

        List<AttendanceDeductionReport> results = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(ATTENDANCE_VS_DEDUCTION_SQL)) {
            ps.setDate(1, Date.valueOf(start));
            ps.setDate(2, Date.valueOf(endExclusive));
            ps.setInt(3, year);
            ps.setInt(4, month);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    results.add(new AttendanceDeductionReport(
                            rs.getString("emp_code"),
                            rs.getString("employee_name"),
                            rs.getString("dept_code"),
                            rs.getInt("logged_days"),
                            rs.getInt("full_present_days"),
                            rs.getInt("half_days"),
                            rs.getInt("absent_days"),
                            nonNull(rs.getBigDecimal("attendance_pct")),
                            nonNull(rs.getBigDecimal("salary_deductions")),
                            nonNull(rs.getBigDecimal("net_salary"))
                    ));
                }
            }
        }
        return results;
    }

    @Override
    public List<TopEarnerReport> getTopEarnersPerDepartment(Connection conn, int year, int month, int topN) throws SQLException {
        List<TopEarnerReport> results = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(TOP_EARNERS_SQL)) {
            ps.setInt(1, year);
            ps.setInt(2, month);
            ps.setInt(3, topN);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    results.add(new TopEarnerReport(
                            rs.getString("dept_code"),
                            rs.getString("dept_name"),
                            rs.getInt("dept_rank"),
                            rs.getString("emp_code"),
                            rs.getString("employee_name"),
                            rs.getString("job_title"),
                            nonNull(rs.getBigDecimal("net_salary")),
                            nonNull(rs.getBigDecimal("dept_avg_net")),
                            nonNull(rs.getBigDecimal("variance_from_dept_avg"))
                    ));
                }
            }
        }
        return results;
    }

    @Override
    public List<OrgHierarchyNode> getOrganizationHierarchy(Connection conn) throws SQLException {
        List<OrgHierarchyNode> results = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(ORG_HIERARCHY_SQL);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                results.add(new OrgHierarchyNode(
                        rs.getString("emp_code"),
                        rs.getString("employee_name"),
                        rs.getString("job_title"),
                        rs.getString("dept_name"),
                        rs.getString("manager_code"),
                        rs.getString("manager_name"),
                        rs.getInt("is_dept_head") == 1
                ));
            }
        }
        return results;
    }

    private static BigDecimal nonNull(BigDecimal value) {
        return value != null ? value : BigDecimal.ZERO;
    }
}