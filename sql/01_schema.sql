-- =============================================================================
-- Enterprise Workforce & Payroll JDBC Engine
-- File: sql/01_schema.sql
-- Standard: Strict 3NF (MySQL 8.0+, InnoDB, utf8mb4)
-- Note: Select target schema (e.g., USE workforce_payroll;) before executing.
-- =============================================================================

SET FOREIGN_KEY_CHECKS = 0;

DROP TABLE IF EXISTS salary_records;
DROP TABLE IF EXISTS attendance;
DROP TABLE IF EXISTS employees;
DROP TABLE IF EXISTS departments;

SET FOREIGN_KEY_CHECKS = 1;

-- -----------------------------------------------------------------------------
-- 1. DEPARTMENTS
-- -----------------------------------------------------------------------------
CREATE TABLE departments (
    department_id    BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    dept_code        VARCHAR(16)     NOT NULL,
    dept_name        VARCHAR(100)    NOT NULL,
    location         VARCHAR(100)    NOT NULL,
    annual_budget    DECIMAL(12,2)   NOT NULL,
    head_employee_id BIGINT UNSIGNED NULL,
    created_at       TIMESTAMP       NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at       TIMESTAMP       NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,

    CONSTRAINT pk_departments PRIMARY KEY (department_id),
    CONSTRAINT uq_departments_code UNIQUE (dept_code),
    CONSTRAINT uq_departments_name UNIQUE (dept_name),
    CONSTRAINT uq_departments_head UNIQUE (head_employee_id),
    CONSTRAINT chk_departments_budget CHECK (annual_budget >= 0.00)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- -----------------------------------------------------------------------------
-- 2. EMPLOYEES (Self-referencing manager_id + FK to departments)
-- -----------------------------------------------------------------------------
CREATE TABLE employees (
    employee_id         BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    emp_code            VARCHAR(20)     NOT NULL,
    first_name          VARCHAR(60)     NOT NULL,
    last_name           VARCHAR(60)     NOT NULL,
    email               VARCHAR(120)    NOT NULL,
    job_title           VARCHAR(100)    NOT NULL,
    hire_date           DATE            NOT NULL,
    employment_status   ENUM('ACTIVE', 'ON_LEAVE', 'TERMINATED') NOT NULL DEFAULT 'ACTIVE',
    base_monthly_salary DECIMAL(12,2)   NOT NULL,
    department_id       BIGINT UNSIGNED NOT NULL,
    manager_id          BIGINT UNSIGNED NULL,
    created_at          TIMESTAMP       NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          TIMESTAMP       NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,

    CONSTRAINT pk_employees PRIMARY KEY (employee_id),
    CONSTRAINT uq_employees_code UNIQUE (emp_code),
    CONSTRAINT uq_employees_email UNIQUE (email),
    CONSTRAINT chk_employees_salary CHECK (base_monthly_salary > 0.00),
    CONSTRAINT fk_employees_department
        FOREIGN KEY (department_id) REFERENCES departments (department_id)
        ON DELETE RESTRICT
        ON UPDATE CASCADE,
    CONSTRAINT fk_employees_manager
        FOREIGN KEY (manager_id) REFERENCES employees (employee_id)
        ON DELETE SET NULL
        ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Resolve circular 1:1 Department Head FK cleanly after both tables exist
ALTER TABLE departments
    ADD CONSTRAINT fk_departments_head
        FOREIGN KEY (head_employee_id) REFERENCES employees (employee_id)
        ON DELETE SET NULL
        ON UPDATE CASCADE;

-- -----------------------------------------------------------------------------
-- 3. ATTENDANCE (Composite UNIQUE prevents duplicate daily punch)
-- -----------------------------------------------------------------------------
CREATE TABLE attendance (
    attendance_id  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    employee_id    BIGINT UNSIGNED NOT NULL,
    work_date      DATE            NOT NULL,
    status         ENUM('PRESENT', 'ABSENT', 'HALF_DAY', 'LEAVE', 'REMOTE') NOT NULL,
    check_in_time  TIME            NULL,
    check_out_time TIME            NULL,
    hours_worked   DECIMAL(4,2)    NOT NULL DEFAULT 0.00,
    remarks        VARCHAR(255)    NULL,
    created_at     TIMESTAMP       NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT pk_attendance PRIMARY KEY (attendance_id),
    CONSTRAINT uq_attendance_emp_date UNIQUE (employee_id, work_date),
    CONSTRAINT chk_attendance_hours CHECK (hours_worked >= 0.00 AND hours_worked <= 24.00),
    CONSTRAINT chk_attendance_times CHECK (
        check_in_time IS NULL OR check_out_time IS NULL OR check_out_time >= check_in_time
    ),
    CONSTRAINT fk_attendance_employee
        FOREIGN KEY (employee_id) REFERENCES employees (employee_id)
        ON DELETE CASCADE
        ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- -----------------------------------------------------------------------------
-- 4. SALARY_RECORDS (Idempotent monthly payroll + STORED generated net_salary)
-- -----------------------------------------------------------------------------
CREATE TABLE salary_records (
    salary_id      BIGINT UNSIGNED   NOT NULL AUTO_INCREMENT,
    employee_id    BIGINT UNSIGNED   NOT NULL,
    pay_year       SMALLINT UNSIGNED NOT NULL,
    pay_month      TINYINT UNSIGNED  NOT NULL,
    base_salary    DECIMAL(12,2)     NOT NULL,
    allowances     DECIMAL(12,2)     NOT NULL DEFAULT 0.00,
    bonus          DECIMAL(12,2)     NOT NULL DEFAULT 0.00,
    deductions     DECIMAL(12,2)     NOT NULL DEFAULT 0.00,
    net_salary     DECIMAL(12,2)     GENERATED ALWAYS AS (base_salary + allowances + bonus - deductions) STORED,
    payment_status ENUM('GENERATED', 'PROCESSED', 'PAID', 'ON_HOLD') NOT NULL DEFAULT 'GENERATED',
    paid_on        DATE              NULL,
    created_at     TIMESTAMP         NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT pk_salary_records PRIMARY KEY (salary_id),
    CONSTRAINT uq_salary_emp_period UNIQUE (employee_id, pay_year, pay_month),
    CONSTRAINT chk_salary_year CHECK (pay_year BETWEEN 2000 AND 2100),
    CONSTRAINT chk_salary_month CHECK (pay_month BETWEEN 1 AND 12),
    CONSTRAINT chk_salary_base CHECK (base_salary > 0.00),
    CONSTRAINT chk_salary_allowances CHECK (allowances >= 0.00),
    CONSTRAINT chk_salary_bonus CHECK (bonus >= 0.00),
    CONSTRAINT chk_salary_deductions CHECK (deductions >= 0.00),
    CONSTRAINT chk_salary_non_negative_net CHECK ((base_salary + allowances + bonus) >= deductions),
    CONSTRAINT fk_salary_employee
        FOREIGN KEY (employee_id) REFERENCES employees (employee_id)
        ON DELETE RESTRICT
        ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- -----------------------------------------------------------------------------
-- 5. SECONDARY INDEXES FOR ANALYTICAL QUERIES & JOINS
-- -----------------------------------------------------------------------------
CREATE INDEX idx_employees_department_status ON employees (department_id, employment_status);
CREATE INDEX idx_employees_manager ON employees (manager_id);
CREATE INDEX idx_attendance_date_status ON attendance (work_date, status);
CREATE INDEX idx_salary_period_status ON salary_records (pay_year, pay_month, payment_status);

-- -----------------------------------------------------------------------------
-- 6. TRIGGERS (MySQL 8 forbids CHECK on AUTO_INCREMENT columns -> Error 3818)
-- -----------------------------------------------------------------------------
DELIMITER $$

CREATE TRIGGER trg_employees_prevent_self_manager_ins
BEFORE INSERT ON employees
FOR EACH ROW
BEGIN
    IF NEW.employee_id IS NOT NULL AND NEW.manager_id IS NOT NULL AND NEW.manager_id = NEW.employee_id THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'Hierarchy violation: an employee cannot be their own manager.';
    END IF;
END$$

CREATE TRIGGER trg_employees_prevent_self_manager_upd
BEFORE UPDATE ON employees
FOR EACH ROW
BEGIN
    IF NEW.manager_id IS NOT NULL AND NEW.manager_id = NEW.employee_id THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'Hierarchy violation: an employee cannot be their own manager.';
    END IF;
END$$

DELIMITER ;