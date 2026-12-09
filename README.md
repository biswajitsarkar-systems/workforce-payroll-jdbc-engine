# Enterprise Workforce & Payroll JDBC Engine

A production-style **Java 17 + Pure JDBC + MySQL 8** workforce, attendance, and payroll engine built for **Week 12 (Advanced Database & JDBC)** of the Next Gen Software Hub 16-Week Java Programming Internship.

---

## Evaluator Quick-Map Table

| Week 12 Topic / Requirement | Primary Java Implementation | SQL Script / Integration Test |
|---|---|---|
| **Database Normalization (Strict 3NF)** | `Department`, `Employee`, `AttendanceRecord`, `SalaryRecord` | [`sql/01_schema.sql`](sql/01_schema.sql) (`GENERATED STORED` `net_salary`, zero transitive deps) |
| **Primary & Foreign Keys / Relationships** | 1:N Dept→Emp, 1:1 Dept Head, Self-FK Manager Tree, 1:N Attendance & Salary | [`sql/01_schema.sql`](sql/01_schema.sql) · [ER Diagram](#entity-relationship-diagram-3nf) |
| **Connection Management** | [`DatabaseConfig`](src/main/java/io/github/biswajitsarkarsystems/workforce/config/DatabaseConfig.java), [`DataSourceProvider`](src/main/java/io/github/biswajitsarkarsystems/workforce/config/DataSourceProvider.java) (HikariCP + Leak Detection) | [`PoolMetrics`](src/main/java/io/github/biswajitsarkarsystems/workforce/config/PoolMetrics.java) |
| **Prepared Statements** | [`JdbcDepartmentDao`](src/main/java/io/github/biswajitsarkarsystems/workforce/dao/jdbc/JdbcDepartmentDao.java), [`JdbcEmployeeDao`](src/main/java/io/github/biswajitsarkarsystems/workforce/dao/jdbc/JdbcEmployeeDao.java) (100% parameterized) | [`SqlExceptionTranslator`](src/main/java/io/github/biswajitsarkarsystems/workforce/exception/SqlExceptionTranslator.java) |
| **Transactions (ACID + Savepoints)** | [`TransactionManager`](src/main/java/io/github/biswajitsarkarsystems/workforce/tx/TransactionManager.java), [`EmployeeService`](src/main/java/io/github/biswajitsarkarsystems/workforce/service/EmployeeService.java), [`PayrollService`](src/main/java/io/github/biswajitsarkarsystems/workforce/service/PayrollService.java) | [`TransactionAndRollbackIntegrationTest`](src/test/java/io/github/biswajitsarkarsystems/workforce/TransactionAndRollbackIntegrationTest.java) |
| **Batch Operations** | [`JdbcAttendanceDao.batchInsert`](src/main/java/io/github/biswajitsarkarsystems/workforce/dao/jdbc/JdbcAttendanceDao.java), [`JdbcSalaryDao.batchInsert`](src/main/java/io/github/biswajitsarkarsystems/workforce/dao/jdbc/JdbcSalaryDao.java) | [`BatchOperationsIntegrationTest`](src/test/java/io/github/biswajitsarkarsystems/workforce/BatchOperationsIntegrationTest.java) |
| **Joins & Analytical Reports** | [`JdbcAnalyticsReportDao`](src/main/java/io/github/biswajitsarkarsystems/workforce/dao/jdbc/JdbcAnalyticsReportDao.java) (`INNER`, `LEFT`, `SELF JOIN`, CTE + `DENSE_RANK()`) | [`sql/03_analytical_queries.sql`](sql/03_analytical_queries.sql) · [`AnalyticsReportsIntegrationTest`](src/test/java/io/github/biswajitsarkarsystems/workforce/AnalyticsReportsIntegrationTest.java) |
| **Documentation & Submission Artifacts** | [`MainApp`](src/main/java/io/github/biswajitsarkarsystems/workforce/MainApp.java) & [`ConsoleMenu`](src/main/java/io/github/biswajitsarkarsystems/workforce/cli/ConsoleMenu.java) | [`docs/architecture-and-design.md`](docs/architecture-and-design.md) · [`sql/02_seed.sql`](sql/02_seed.sql) |

---

## Submission Artifacts Index

- **Java Application:** `src/main/java/io/github/biswajitsarkarsystems/workforce/`
- **SQL Database Scripts:**
  - [`sql/01_schema.sql`](sql/01_schema.sql) — Strict 3NF DDL, PK/FK constraints, CHECK constraints, indexes, and self-manager MySQL triggers
  - [`sql/02_seed.sql`](sql/02_seed.sql) — Multi-department org tree (including vacant R&D department for `LEFT JOIN` verification), Nov 2026 attendance, and payroll data
  - [`sql/03_analytical_queries.sql`](sql/03_analytical_queries.sql) — 4 analytical reports (`LEFT JOIN`, `INNER JOIN`, `SELF JOIN`, CTE + Window Functions)
- **Technical Report & Architecture Documentation:** [`docs/architecture-and-design.md`](docs/architecture-and-design.md)
- **ER & Architecture Diagrams:** Inline Mermaid diagrams below + MySQL Workbench EER screenshot in [`docs/screenshots/`](docs/screenshots/)

---

## Entity-Relationship Diagram (3NF)

```mermaid
erDiagram
    DEPARTMENTS ||--o{ EMPLOYEES : "employs (department_id)"
    EMPLOYEES |o--o| DEPARTMENTS : "heads (head_employee_id)"
    EMPLOYEES |o--o{ EMPLOYEES : "manages (manager_id)"
    EMPLOYEES ||--o{ ATTENDANCE : "logs"
    EMPLOYEES ||--o{ SALARY_RECORDS : "receives"

    DEPARTMENTS {
        bigint department_id PK
        varchar dept_code UK
        varchar dept_name UK
        varchar location
        decimal annual_budget
        bigint head_employee_id FK
    }

    EMPLOYEES {
        bigint employee_id PK
        varchar emp_code UK
        varchar first_name
        varchar last_name
        varchar email UK
        varchar job_title
        date hire_date
        enum employment_status
        decimal base_monthly_salary
        bigint department_id FK
        bigint manager_id FK
    }

    ATTENDANCE {
        bigint attendance_id PK
        bigint employee_id FK
        date work_date
        enum status
        time check_in_time
        time check_out_time
        decimal hours_worked
    }

    SALARY_RECORDS {
        bigint salary_id PK
        bigint employee_id FK
        smallint pay_year
        tinyint pay_month
        decimal base_salary
        decimal allowances
        decimal bonus
        decimal deductions
        decimal net_salary
        enum payment_status
    }
```

## Application Architecture Flowchart

```mermaid
flowchart LR
    CLI["ConsoleMenu / MainApp"] --> SVC["Service Layer<br/>Department / Employee / Attendance / Payroll / Report"]
    SVC --> TX["TransactionManager<br/>Manual Commit, Rollback & Savepoints"]
    TX --> POOL["DataSourceProvider<br/>HikariCP Pool + Leak Detection"]
    SVC --> DAO["Pure JDBC DAOs<br/>PreparedStatement + Chunked Batching"]
    TX -. "passes active Connection" .-> DAO
    DAO --> ERR["SqlExceptionTranslator<br/>1062 / 1451 / 1452 / 3819 / 45000"]
    POOL --> DB[("MySQL 8.0<br/>Strict 3NF Schema")]
    DAO --> DB
```

---

## Tech Stack & Environment

- **Language & Build:** Java 17 target (`<maven.compiler.release>17</maven.compiler.release>` compiled on Eclipse Temurin JDK 25), Apache Maven 3.9+
- **Database:** MySQL 8.0 (InnoDB, `utf8mb4`), MySQL Connector/J `8.4.0`
- **Connection Pooling:** HikariCP `5.1.0` (`rewriteBatchedStatements=true`, `cachePrepStmts=true`, `leakDetectionThreshold=3000ms`)
- **Testing & Logging:** JUnit 5 (`5.11.3`), SLF4J + Logback

---

## Setup & Quick Start

### 1. Provision MySQL 8 (Local or Docker)

**Option A — Docker Compose (fastest):**
```powershell
Copy-Item .env.example .env
# Edit .env with your local passwords, then start MySQL 8:
docker compose --env-file .env -f docker/docker-compose.yml up -d
```

**Option B — Local MySQL 8.0:**
Run [`docker/init/00_create_databases.sql`](docker/init/00_create_databases.sql) (replacing `'%'` with `'localhost'` if needed) and ensure trigger creation is permitted for `workforce_user`:
```sql
SET PERSIST log_bin_trust_function_creators = 1;
```

### 2. Load Schema & Seed Data
Select `workforce_payroll` in MySQL Workbench / DBeaver and execute:
1. [`sql/01_schema.sql`](sql/01_schema.sql)
2. [`sql/02_seed.sql`](sql/02_seed.sql)

### 3. Configure Database Credentials (Zero Secrets in Git)
Copy the committed templates locally (both `db.properties` and `db.test.properties` are git-ignored) or export `DB_URL`, `DB_USER`, `DB_PASSWORD`:
```powershell
Copy-Item src/main/resources/db.properties.example src/main/resources/db.properties
Copy-Item src/test/resources/db.test.properties.example src/test/resources/db.test.properties
```

### 4. Run Application & Integration Tests
```powershell
# Run formatted live demo showcase (Nov 2026 dataset + HikariCP metrics + 4 SQL reports)
mvn clean compile exec:java "-Dexec.args=--demo"

# Launch interactive menu-driven CLI
mvn exec:java

# Execute all 13 JUnit 5 MySQL integration tests against workforce_payroll_test
mvn clean test
```

---

## Execution Screenshots

### 1. Live CLI Showcase — Directory & Department Payroll Summary
![CLI Workforce Directory and Payroll Summary](docs/screenshots/01a-cli-directory-and-payroll.png)

### 2. Live CLI Showcase — Analytical SQL Reports & HikariCP Pool Health
![CLI Analytical Reports and Pool Health](docs/screenshots/01b-cli-analytical-reports.png)

### 3. JUnit 5 MySQL Integration Test Suite (13/13 Passing)
![JUnit 5 Integration Tests](docs/screenshots/02-junit-integration-tests.png)

### 4. Reverse-Engineered 3NF EER Diagram (MySQL Workbench)
![MySQL Workbench EER Diagram](docs/screenshots/03-mysql-workbench-eer.png)

### 5. Analytical SQL Query Results in MySQL Workbench
![MySQL Workbench Analytical Queries](docs/screenshots/04-mysql-analytical-queries.png)

---

## Bonus Engineering Features (Beyond Baseline Requirements)

- **HikariCP Pool Telemetry & Leak Detection:** Live active/idle/awaiting connection metrics via `HikariPoolMXBean` and 3-second leak alerts.
- **JDBC Savepoint Partial Rollback:** `AttendanceService.batchIngestWithSavepointRecovery` isolates bad rows (e.g., invalid FK or duplicate punch) inside a single transaction without discarding valid records.
- **MySQL 8 `GENERATED ALWAYS ... STORED` Column:** `salary_records.net_salary` is computed and persisted by the database engine, eliminating transitive drift.
- **Self-Manager Database Triggers:** Works around MySQL 8's `Error 3818` restriction on `AUTO_INCREMENT` `CHECK` constraints using `BEFORE INSERT`/`BEFORE UPDATE` triggers with `SQLSTATE '45000'`.
- **Vendor-Specific SQL Exception Translation:** Translates raw MySQL codes (`1062`, `1451`, `1452`, `3819`, `1644`) into typed Java exceptions (`DuplicateRecordException`, `ReferentialIntegrityException`, `ValidationException`).
- **Destructive-Test Guardrail:** `DatabaseTestSupport` refuses to execute schema resets unless the configured JDBC URL explicitly targets a `_test` database.

---

## Known Limitations

- **Single-Node RDBMS Scope:** Designed for a single MySQL 8 instance; distributed transactions (XA/2PC) and read-replica routing are intentionally out of scope.
- **Simplified Payroll Rules:** Monthly payroll applies a flat 10% allowance rate and a 22-working-day pro-rata deduction formula without statutory tax slabs (PF/TDS/ESI).
- **Console UI Only:** Exposes an interactive terminal CLI rather than a REST API (no Spring/web layer by design to keep Week 12 focused on pure JDBC).
- **Integration Tests Require Live MySQL 8:** Tests run against a real `workforce_payroll_test` database rather than an in-memory H2 mock so MySQL-specific triggers, `STORED` generated columns, and window functions are faithfully verified.
- **Payroll Eligibility & Proration Scope:** `PayrollService.runMonthlyPayroll` processes `ACTIVE` employees only (`ON_LEAVE` staff are excluded) and does not prorate base salary by hire date for mid-month joiners.