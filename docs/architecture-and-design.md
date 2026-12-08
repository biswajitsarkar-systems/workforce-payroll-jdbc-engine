# Enterprise Workforce & Payroll JDBC Engine — Architecture & Design Document

## 1. System Overview

The **Enterprise Workforce & Payroll JDBC Engine** is a production-style, layered Pure JDBC application targeting **Java 17** and **MySQL 8.0+**. Instead of relying on an ORM or basic single-file CRUD scripts, it demonstrates explicit database engineering fundamentals: strict **3NF normalization**, **HikariCP** connection pooling, manual **ACID transactions** with **JDBC Savepoints**, chunked **PreparedStatement batching**, and analytical SQL reporting (`INNER JOIN`, `LEFT JOIN`, `SELF JOIN`, CTEs, and Window Functions).

---

## 2. Layered Architecture

| Layer | Package | Responsibility |
|---|---|---|
| **Configuration & Pool** | `config/` | Resolves credentials (`Env Vars > local db.properties`), initializes **HikariCP** with prepared statement caching, `rewriteBatchedStatements=true`, leak detection (`3000ms`), and live `PoolMetrics`. |
| **Transaction Engine** | `tx/` | Centralizes manual `setAutoCommit(false)`, isolation level control, full `rollback()`, partial `rollback(Savepoint)`, and safe connection state restoration before returning to the pool. |
| **Exception Translation** | `exception/` | Maps vendor-specific MySQL error codes (`1062` duplicate, `1451`/`1452` FK violation, `3819` CHECK violation, `1644`/SQLState `45000` trigger signals) into clean domain exceptions. |
| **Data Access (DAO)** | `dao/` & `dao/jdbc/` | Pure JDBC `PreparedStatement` queries with explicit column projections (zero `SELECT *`), generated key retrieval, and 500-row chunked `addBatch()`/`executeBatch()` operations. DAOs accept an external `Connection` and never commit or close it directly. |
| **Domain Services** | `service/` | Enforces business invariants and transaction boundaries across multi-table operations (atomic onboarding, department head reassignment, Savepoint attendance ingestion, pro-rata monthly payroll). |
| **CLI Presentation** | `cli/` | Menu-driven console interface, ASCII `TablePrinter`, and a `--demo` showcase runner. |

---

## 3. Strict 3NF Schema Normalization Proof

All four core tables in [`sql/01_schema.sql`](../sql/01_schema.sql) satisfy **1NF, 2NF, and 3NF**:

1. **First Normal Form (1NF):**
   - Every column stores a single atomic value (`first_name`, `last_name`, `work_date`, `check_in_time`, `check_out_time`).
   - Zero repeating groups or comma-separated lists.
   - Every table has an immutable surrogate `BIGINT UNSIGNED AUTO_INCREMENT` primary key.
2. **Second Normal Form (2NF):**
   - Because all tables use single-column surrogate PKs, partial key dependencies are eliminated.
   - Natural business uniqueness is enforced via explicit `UNIQUE` keys: `(dept_code)`, `(emp_code)`, `(email)`, `(employee_id, work_date)`, and `(employee_id, pay_year, pay_month)`.
3. **Third Normal Form (3NF):**
   - Department metadata (`dept_name`, `location`, `annual_budget`) lives strictly in `departments` — `employees` references only `department_id`.
   - Manager metadata is resolved via the self-referencing FK `employees.manager_id -> employees.employee_id`.
   - `salary_records.net_salary` is implemented as a MySQL **`GENERATED ALWAYS AS (base_salary + allowances + bonus - deductions) STORED`** column rather than a manually mutable column, eliminating transitive update anomalies while remaining indexable.
   - `salary_records.base_salary` intentionally snapshots the employee's pay rate at the time of payroll generation so future raises do not corrupt historical payslips.

### Circular FK & Self-Manager Constraint Strategy
- **Circular Department Head FK:** `departments.head_employee_id` references `employees.employee_id` while `employees.department_id` references `departments.department_id`. The `fk_departments_head` constraint is attached via `ALTER TABLE` after both tables exist, with `ON DELETE SET NULL` and `UNIQUE(head_employee_id)`.
- **Self-Manager Guard (MySQL 8 Error 3818 Workaround):** MySQL 8 prohibits `CHECK` constraints that reference `AUTO_INCREMENT` columns (`employee_id`). Self-management (`manager_id = employee_id`) is therefore enforced at **both** the database level (`BEFORE INSERT` and `BEFORE UPDATE` triggers signaling `SQLSTATE '45000'`) and the Java Service layer.

---

## 4. Transaction & Concurrency Patterns

| Operation | Transaction Boundary | Failure Behavior |
|---|---|---|
| `EmployeeService.onboardEmployee(emp, true)` | Single manual TX (`INSERT employee` + `UPDATE departments.head_employee_id`) | If head promotion fails (e.g., non-ACTIVE status), the `INSERT` rolls back completely. |
| `EmployeeService.transferEmployee(...)` | Multi-table manual TX (clears old dept head if applicable + updates employee dept & manager) | Prevents dangling cross-department heads; rolls back atomically on invalid FK or self-manager. |
| `AttendanceService.batchIngestAtomic(...)` | Single manual TX with chunked `PreparedStatement.executeBatch()` | All-or-nothing: any duplicate `(employee_id, work_date)` rolls back the entire batch. |
| `AttendanceService.batchIngestWithSavepointRecovery(...)` | Outer manual TX + per-row `Connection.setSavepoint(...)` | Invalid rows (e.g., broken FK) roll back only to their savepoint; valid rows commit cleanly. |
| `PayrollService.runMonthlyPayroll(...)` | Single manual TX (`SELECT active employees` + `SELECT monthly attendance` + batch `INSERT salary_records`) | Idempotent per period via `UNIQUE(employee_id, pay_year, pay_month)`. Re-runs fail atomically without partial writes. |

---

## 5. Analytical SQL Engineering

All reporting queries in [`sql/03_analytical_queries.sql`](../sql/03_analytical_queries.sql) and `JdbcAnalyticsReportDao` avoid `SELECT *` and use index-friendly range predicates (`work_date >= ? AND work_date < ?` instead of `YEAR(work_date) = ?`):

1. **Department Payroll Summary (`LEFT JOIN` + Aggregation):** Preserves departments with zero employees (`R&D Security Labs`) and computes annualized budget utilization %.
2. **Attendance % vs Salary Deductions (`INNER JOIN` + `LEFT JOIN` + `CASE`):** Correlates full days, half-days (`0.5` weight), and absences directly against monthly payroll deductions.
3. **Top Earners per Department (`CTE` + `DENSE_RANK()` + `AVG() OVER`):** Ranks employees within each department partition and calculates variance from department average net pay.
4. **Organization Reporting Hierarchy (`SELF JOIN`):** Resolves the multi-level manager tree and highlights department heads.

---

## 6. Verification Strategy

Integration tests execute against an isolated **`workforce_payroll_test`** schema (guarded against accidental execution on non-`_test` URLs in `DatabaseTestSupport`). Before each test, `sql/01_schema.sql` and `sql/02_seed.sql` are cleanly re-applied, validating:
- **5 ACID & Integrity tests** (`TransactionAndRollbackIntegrationTest`)
- **4 JDBC Batch, Savepoint & Payroll tests** (`BatchOperationsIntegrationTest`)
- **4 Analytical SQL JOIN/CTE/Window tests** (`AnalyticsReportsIntegrationTest`)