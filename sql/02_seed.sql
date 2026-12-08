-- =============================================================================
-- Enterprise Workforce & Payroll JDBC Engine
-- File: sql/02_seed.sql
-- Purpose: Realistic multi-department org tree, Nov 2026 attendance & payroll
-- =============================================================================

-- 1. Departments (head_employee_id assigned after employees are created)
INSERT INTO departments (dept_code, dept_name, location, annual_budget) VALUES
    ('ENG', 'Backend Engineering', 'Kolkata - Sector V', 18000000.00),
    ('SRE', 'Platform & SRE',      'Bengaluru',          12500000.00),
    ('DAT', 'Data & Analytics',    'Hyderabad',          10000000.00),
    ('OPS', 'People Operations',   'Kolkata - New Town',  6500000.00),
    ('RND', 'R&D Security Labs',   'Pune',                5000000.00);

SET @dept_eng = (SELECT department_id FROM departments WHERE dept_code = 'ENG');
SET @dept_sre = (SELECT department_id FROM departments WHERE dept_code = 'SRE');
SET @dept_dat = (SELECT department_id FROM departments WHERE dept_code = 'DAT');
SET @dept_ops = (SELECT department_id FROM departments WHERE dept_code = 'OPS');

-- 2. Employees (Level 1: Executive -> Level 2: Dept Leads -> Level 3: ICs)
INSERT INTO employees (emp_code, first_name, last_name, email, job_title, hire_date, employment_status, base_monthly_salary, department_id, manager_id) VALUES
    ('EMP-1001', 'Arjun',   'Mehta',       'arjun.mehta@workforce.io',   'VP of Engineering',        '2022-01-15', 'ACTIVE', 240000.00, @dept_eng, NULL);

SET @emp_arjun = (SELECT employee_id FROM employees WHERE emp_code = 'EMP-1001');

INSERT INTO employees (emp_code, first_name, last_name, email, job_title, hire_date, employment_status, base_monthly_salary, department_id, manager_id) VALUES
    ('EMP-1002', 'Priya',   'Chatterjee',  'priya.c@workforce.io',       'Principal Backend Lead',   '2022-06-01', 'ACTIVE', 175000.00, @dept_eng, @emp_arjun),
    ('EMP-1003', 'Rohan',   'Deshmukh',    'rohan.d@workforce.io',       'Staff SRE Lead',           '2023-02-10', 'ACTIVE', 165000.00, @dept_sre, @emp_arjun),
    ('EMP-1004', 'Ananya',  'Iyer',        'ananya.iyer@workforce.io',   'Lead Data Scientist',      '2023-04-20', 'ACTIVE', 160000.00, @dept_dat, @emp_arjun),
    ('EMP-1005', 'Saurabh', 'Banerjee',    'saurabh.b@workforce.io',     'Head of People Ops',       '2022-09-05', 'ACTIVE', 135000.00, @dept_ops, @emp_arjun);

SET @emp_priya   = (SELECT employee_id FROM employees WHERE emp_code = 'EMP-1002');
SET @emp_rohan   = (SELECT employee_id FROM employees WHERE emp_code = 'EMP-1003');
SET @emp_ananya  = (SELECT employee_id FROM employees WHERE emp_code = 'EMP-1004');
SET @emp_saurabh = (SELECT employee_id FROM employees WHERE emp_code = 'EMP-1005');

INSERT INTO employees (emp_code, first_name, last_name, email, job_title, hire_date, employment_status, base_monthly_salary, department_id, manager_id) VALUES
    ('EMP-1006', 'Kabir',   'Sen',         'kabir.sen@workforce.io',     'Senior Java Engineer',     '2024-01-12', 'ACTIVE', 120000.00, @dept_eng, @emp_priya),
    ('EMP-1007', 'Meera',   'Nair',        'meera.nair@workforce.io',    'Java Backend Engineer',    '2024-07-01', 'ACTIVE',  95000.00, @dept_eng, @emp_priya),
    ('EMP-1008', 'Vikram',  'Kulkarni',    'vikram.k@workforce.io',      'Cloud Reliability Eng',    '2024-03-18', 'ACTIVE', 110000.00, @dept_sre, @emp_rohan),
    ('EMP-1009', 'Diya',    'Roy',         'diya.roy@workforce.io',      'Analytics Engineer',       '2025-01-10', 'ACTIVE',  90000.00, @dept_dat, @emp_ananya);

SET @emp_kabir  = (SELECT employee_id FROM employees WHERE emp_code = 'EMP-1006');
SET @emp_meera  = (SELECT employee_id FROM employees WHERE emp_code = 'EMP-1007');
SET @emp_vikram = (SELECT employee_id FROM employees WHERE emp_code = 'EMP-1008');
SET @emp_diya   = (SELECT employee_id FROM employees WHERE emp_code = 'EMP-1009');

-- 3. Assign Department Heads (1:1 circular FK)
UPDATE departments SET head_employee_id = @emp_priya   WHERE department_id = @dept_eng;
UPDATE departments SET head_employee_id = @emp_rohan   WHERE department_id = @dept_sre;
UPDATE departments SET head_employee_id = @emp_ananya  WHERE department_id = @dept_dat;
UPDATE departments SET head_employee_id = @emp_saurabh WHERE department_id = @dept_ops;

-- 4. Attendance Logs for Nov 2026 (Sample 5-day workweek: 2026-11-02 to 2026-11-06)
INSERT INTO attendance (employee_id, work_date, status, check_in_time, check_out_time, hours_worked, remarks) VALUES
    -- Arjun (5/5 present)
    (@emp_arjun,  '2026-11-02', 'PRESENT',  '09:15:00', '18:15:00', 9.00, NULL),
    (@emp_arjun,  '2026-11-03', 'PRESENT',  '09:10:00', '18:10:00', 9.00, NULL),
    (@emp_arjun,  '2026-11-04', 'REMOTE',   '09:30:00', '18:00:00', 8.50, 'Architecture review'),
    (@emp_arjun,  '2026-11-05', 'PRESENT',  '09:20:00', '18:20:00', 9.00, NULL),
    (@emp_arjun,  '2026-11-06', 'PRESENT',  '09:15:00', '17:45:00', 8.50, NULL),

    -- Priya (5/5 present)
    (@emp_priya,  '2026-11-02', 'PRESENT',  '09:30:00', '18:30:00', 9.00, NULL),
    (@emp_priya,  '2026-11-03', 'PRESENT',  '09:25:00', '18:25:00', 9.00, NULL),
    (@emp_priya,  '2026-11-04', 'PRESENT',  '09:30:00', '18:00:00', 8.50, NULL),
    (@emp_priya,  '2026-11-05', 'REMOTE',   '09:45:00', '18:15:00', 8.50, 'Release prep'),
    (@emp_priya,  '2026-11-06', 'PRESENT',  '09:30:00', '18:00:00', 8.50, NULL),

    -- Rohan (4 full, 1 leave)
    (@emp_rohan,  '2026-11-02', 'PRESENT',  '10:00:00', '19:00:00', 9.00, NULL),
    (@emp_rohan,  '2026-11-03', 'PRESENT',  '10:00:00', '18:30:00', 8.50, NULL),
    (@emp_rohan,  '2026-11-04', 'LEAVE',    NULL,       NULL,       0.00, 'Approved casual leave'),
    (@emp_rohan,  '2026-11-05', 'PRESENT',  '09:50:00', '18:50:00', 9.00, NULL),
    (@emp_rohan,  '2026-11-06', 'REMOTE',   '10:00:00', '18:30:00', 8.50, NULL),

    -- Ananya (5/5 present)
    (@emp_ananya, '2026-11-02', 'PRESENT',  '09:30:00', '18:00:00', 8.50, NULL),
    (@emp_ananya, '2026-11-03', 'REMOTE',   '09:30:00', '18:00:00', 8.50, NULL),
    (@emp_ananya, '2026-11-04', 'PRESENT',  '09:30:00', '18:30:00', 9.00, NULL),
    (@emp_ananya, '2026-11-05', 'PRESENT',  '09:30:00', '18:00:00', 8.50, NULL),
    (@emp_ananya, '2026-11-06', 'PRESENT',  '09:30:00', '18:00:00', 8.50, NULL),

    -- Saurabh (4 full, 1 half-day)
    (@emp_saurabh,'2026-11-02', 'PRESENT',  '09:30:00', '18:00:00', 8.50, NULL),
    (@emp_saurabh,'2026-11-03', 'PRESENT',  '09:30:00', '18:00:00', 8.50, NULL),
    (@emp_saurabh,'2026-11-04', 'HALF_DAY', '09:30:00', '13:30:00', 4.00, 'Medical appointment'),
    (@emp_saurabh,'2026-11-05', 'PRESENT',  '09:30:00', '18:00:00', 8.50, NULL),
    (@emp_saurabh,'2026-11-06', 'PRESENT',  '09:30:00', '18:00:00', 8.50, NULL),

    -- Kabir (3 full, 1 half-day, 1 absent)
    (@emp_kabir,  '2026-11-02', 'PRESENT',  '09:45:00', '18:15:00', 8.50, NULL),
    (@emp_kabir,  '2026-11-03', 'ABSENT',   NULL,       NULL,       0.00, 'Unplanned absence'),
    (@emp_kabir,  '2026-11-04', 'PRESENT',  '09:30:00', '18:30:00', 9.00, NULL),
    (@emp_kabir,  '2026-11-05', 'HALF_DAY', '09:30:00', '13:30:00', 4.00, 'Personal errand'),
    (@emp_kabir,  '2026-11-06', 'PRESENT',  '09:30:00', '18:00:00', 8.50, NULL),

    -- Meera (4 full, 1 absent)
    (@emp_meera,  '2026-11-02', 'PRESENT',  '09:30:00', '18:00:00', 8.50, NULL),
    (@emp_meera,  '2026-11-03', 'PRESENT',  '09:30:00', '18:00:00', 8.50, NULL),
    (@emp_meera,  '2026-11-04', 'REMOTE',   '09:30:00', '18:00:00', 8.50, NULL),
    (@emp_meera,  '2026-11-05', 'ABSENT',   NULL,       NULL,       0.00, 'Unplanned absence'),
    (@emp_meera,  '2026-11-06', 'PRESENT',  '09:30:00', '18:00:00', 8.50, NULL),

    -- Vikram (5/5 present)
    (@emp_vikram, '2026-11-02', 'PRESENT',  '10:00:00', '18:30:00', 8.50, NULL),
    (@emp_vikram, '2026-11-03', 'PRESENT',  '10:00:00', '18:30:00', 8.50, NULL),
    (@emp_vikram, '2026-11-04', 'PRESENT',  '10:00:00', '18:30:00', 8.50, NULL),
    (@emp_vikram, '2026-11-05', 'REMOTE',   '10:00:00', '18:30:00', 8.50, NULL),
    (@emp_vikram, '2026-11-06', 'PRESENT',  '10:00:00', '18:30:00', 8.50, NULL),

    -- Diya (3 full, 2 absent)
    (@emp_diya,   '2026-11-02', 'PRESENT',  '09:30:00', '18:00:00', 8.50, NULL),
    (@emp_diya,   '2026-11-03', 'ABSENT',   NULL,       NULL,       0.00, 'Unplanned absence'),
    (@emp_diya,   '2026-11-04', 'ABSENT',   NULL,       NULL,       0.00, 'Unplanned absence'),
    (@emp_diya,   '2026-11-05', 'PRESENT',  '09:30:00', '18:00:00', 8.50, NULL),
    (@emp_diya,   '2026-11-06', 'PRESENT',  '09:30:00', '18:00:00', 8.50, NULL);

-- 5. Salary Records for Nov 2026 (net_salary auto-computed by MySQL STORED column)
INSERT INTO salary_records (employee_id, pay_year, pay_month, base_salary, allowances, bonus, deductions, payment_status, paid_on) VALUES
    (@emp_arjun,   2026, 11, 240000.00, 24000.00, 20000.00,     0.00, 'PAID', '2026-11-30'),
    (@emp_priya,   2026, 11, 175000.00, 17500.00, 15000.00,     0.00, 'PAID', '2026-11-30'),
    (@emp_rohan,   2026, 11, 165000.00, 16500.00, 10000.00,     0.00, 'PAID', '2026-11-30'),
    (@emp_ananya,  2026, 11, 160000.00, 16000.00, 12000.00,     0.00, 'PAID', '2026-11-30'),
    (@emp_saurabh, 2026, 11, 135000.00, 13500.00,  5000.00,  3068.18, 'PAID', '2026-11-30'),
    (@emp_kabir,   2026, 11, 120000.00, 12000.00,  5000.00,  8181.82, 'PAID', '2026-11-30'),
    (@emp_meera,   2026, 11,  95000.00,  9500.00,  3000.00,  4318.18, 'PAID', '2026-11-30'),
    (@emp_vikram,  2026, 11, 110000.00, 11000.00,  8000.00,     0.00, 'PAID', '2026-11-30'),
    (@emp_diya,    2026, 11,  90000.00,  9000.00,     0.00,  8181.82, 'PAID', '2026-11-30');