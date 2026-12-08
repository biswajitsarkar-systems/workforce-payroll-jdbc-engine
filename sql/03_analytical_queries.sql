-- =============================================================================
-- Enterprise Workforce & Payroll JDBC Engine
-- File: sql/03_analytical_queries.sql
-- Purpose: Production SQL reports (INNER JOIN, LEFT JOIN, SELF JOIN, CTE + Window)
-- =============================================================================

-- -----------------------------------------------------------------------------
-- REPORT 1: Department Payroll Summary (LEFT JOIN + Aggregation + Budget Usage)
-- Notice: Includes empty departments like 'R&D Security Labs' with 0.00 payroll.
-- -----------------------------------------------------------------------------
SELECT
    d.dept_code,
    d.dept_name,
    COALESCE(CONCAT(h.first_name, ' ', h.last_name), 'VACANT') AS department_head,
    COUNT(DISTINCT e.employee_id)                              AS headcount,
    COALESCE(SUM(s.base_salary + s.allowances + s.bonus), 0.00) AS total_gross_payroll,
    COALESCE(SUM(s.deductions), 0.00)                          AS total_deductions,
    COALESCE(SUM(s.net_salary), 0.00)                          AS total_net_payroll,
    d.annual_budget,
    ROUND(
        (COALESCE(SUM(s.net_salary), 0.00) * 12 / NULLIF(d.annual_budget, 0)) * 100,
        2
    ) AS annualized_budget_utilization_pct
FROM departments d
LEFT JOIN employees h
    ON d.head_employee_id = h.employee_id
LEFT JOIN employees e
    ON d.department_id = e.department_id
   AND e.employment_status = 'ACTIVE'
LEFT JOIN salary_records s
    ON e.employee_id = s.employee_id
   AND s.pay_year = 2026
   AND s.pay_month = 11
GROUP BY d.department_id, d.dept_code, d.dept_name, h.first_name, h.last_name, d.annual_budget
ORDER BY total_net_payroll DESC, d.dept_code ASC;

-- -----------------------------------------------------------------------------
-- REPORT 2: Attendance % vs Salary Deductions (INNER JOIN + LEFT JOIN + CASE)
-- -----------------------------------------------------------------------------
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
   AND a.work_date >= '2026-11-01'
   AND a.work_date <  '2026-12-01'
LEFT JOIN salary_records s
    ON e.employee_id = s.employee_id
   AND s.pay_year = 2026
   AND s.pay_month = 11
GROUP BY e.employee_id, e.emp_code, e.first_name, e.last_name, d.dept_code, s.deductions, s.net_salary
ORDER BY attendance_pct ASC, salary_deductions DESC;

-- -----------------------------------------------------------------------------
-- REPORT 3: Top 2 Earners per Department (CTE + DENSE_RANK + Window AVG)
-- -----------------------------------------------------------------------------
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
    WHERE s.pay_year = 2026
      AND s.pay_month = 11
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
WHERE dept_rank <= 2
ORDER BY dept_code ASC, dept_rank ASC, emp_code ASC;

-- -----------------------------------------------------------------------------
-- REPORT 4: Organization Reporting Hierarchy (SELF JOIN on employees)
-- -----------------------------------------------------------------------------
SELECT
    e.emp_code,
    CONCAT(e.first_name, ' ', e.last_name) AS employee_name,
    e.job_title,
    d.dept_name,
    COALESCE(m.emp_code, 'TOP-LEVEL')      AS manager_code,
    COALESCE(CONCAT(m.first_name, ' ', m.last_name), 'Board / Executive') AS manager_name,
    CASE WHEN d.head_employee_id = e.employee_id THEN 'YES' ELSE 'NO' END AS is_dept_head
FROM employees e
INNER JOIN departments d
    ON e.department_id = d.department_id
LEFT JOIN employees m
    ON e.manager_id = m.employee_id
ORDER BY (e.manager_id IS NOT NULL), d.dept_code, e.emp_code;