package io.github.biswajitsarkarsystems.workforce;

import io.github.biswajitsarkarsystems.workforce.config.DataSourceProvider;
import io.github.biswajitsarkarsystems.workforce.dao.AttendanceDao;
import io.github.biswajitsarkarsystems.workforce.dao.DepartmentDao;
import io.github.biswajitsarkarsystems.workforce.dao.EmployeeDao;
import io.github.biswajitsarkarsystems.workforce.dao.SalaryDao;
import io.github.biswajitsarkarsystems.workforce.dao.jdbc.JdbcAttendanceDao;
import io.github.biswajitsarkarsystems.workforce.dao.jdbc.JdbcDepartmentDao;
import io.github.biswajitsarkarsystems.workforce.dao.jdbc.JdbcEmployeeDao;
import io.github.biswajitsarkarsystems.workforce.dao.jdbc.JdbcSalaryDao;
import io.github.biswajitsarkarsystems.workforce.exception.DuplicateRecordException;
import io.github.biswajitsarkarsystems.workforce.model.AttendanceRecord;
import io.github.biswajitsarkarsystems.workforce.model.Employee;
import io.github.biswajitsarkarsystems.workforce.model.SalaryRecord;
import io.github.biswajitsarkarsystems.workforce.model.report.BatchIngestResult;
import io.github.biswajitsarkarsystems.workforce.service.AttendanceService;
import io.github.biswajitsarkarsystems.workforce.service.EmployeeService;
import io.github.biswajitsarkarsystems.workforce.service.PayrollService;
import io.github.biswajitsarkarsystems.workforce.support.DatabaseTestSupport;
import io.github.biswajitsarkarsystems.workforce.tx.TransactionManager;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class BatchOperationsIntegrationTest {

    private static DataSourceProvider pool;
    private static EmployeeService employeeService;
    private static AttendanceService attendanceService;
    private static PayrollService payrollService;

    @BeforeAll
    static void initPool() {
        pool = DatabaseTestSupport.createTestPool();
        TransactionManager txManager = new TransactionManager(pool.getDataSource());
        DepartmentDao departmentDao = new JdbcDepartmentDao();
        EmployeeDao employeeDao = new JdbcEmployeeDao();
        AttendanceDao attendanceDao = new JdbcAttendanceDao();
        SalaryDao salaryDao = new JdbcSalaryDao();

        employeeService = new EmployeeService(txManager, employeeDao, departmentDao);
        attendanceService = new AttendanceService(txManager, attendanceDao);
        payrollService = new PayrollService(txManager, employeeDao, attendanceDao, salaryDao);
    }

    @AfterAll
    static void closePool() {
        if (pool != null) {
            pool.close();
        }
    }

    @BeforeEach
    void resetDb() {
        DatabaseTestSupport.resetSchemaAndSeed(pool);
    }

    @Test
    void atomicBatchInsertShouldPersistAllActiveEmployeeAttendance() {
        LocalDate targetDate = LocalDate.of(2026, 12, 1);
        List<Employee> employees = employeeService.listAll();
        List<AttendanceRecord> batch = new ArrayList<>();
        for (Employee e : employees) {
            batch.add(new AttendanceRecord(
                    e.getEmployeeId(), targetDate, AttendanceRecord.AttendanceStatus.PRESENT,
                    LocalTime.of(9, 30), LocalTime.of(18, 0), new BigDecimal("8.50"), "Batch test"
            ));
        }

        int inserted = attendanceService.batchIngestAtomic(batch);
        assertEquals(9, inserted);
        assertEquals(9, attendanceService.getAttendanceByDate(targetDate).size());
    }

    @Test
    void atomicBatchInsertShouldRollbackAllRowsOnDuplicateFailure() {
        Employee arjun = employeeService.getByCode("EMP-1001");
        Employee priya = employeeService.getByCode("EMP-1002");
        LocalDate newDate = LocalDate.of(2026, 12, 5);

        List<AttendanceRecord> batchWithDuplicate = List.of(
                new AttendanceRecord(arjun.getEmployeeId(), newDate, AttendanceRecord.AttendanceStatus.PRESENT,
                        LocalTime.of(9, 30), LocalTime.of(18, 0), new BigDecimal("8.50"), "Valid 1"),
                new AttendanceRecord(priya.getEmployeeId(), newDate, AttendanceRecord.AttendanceStatus.PRESENT,
                        LocalTime.of(9, 30), LocalTime.of(18, 0), new BigDecimal("8.50"), "Valid 2"),
                // Duplicate of existing seeded row (2026-11-02)
                new AttendanceRecord(arjun.getEmployeeId(), LocalDate.of(2026, 11, 2), AttendanceRecord.AttendanceStatus.PRESENT,
                        LocalTime.of(9, 30), LocalTime.of(18, 0), new BigDecimal("8.50"), "Duplicate")
        );

        assertThrows(DuplicateRecordException.class, () -> attendanceService.batchIngestAtomic(batchWithDuplicate));
        assertEquals(0, attendanceService.getAttendanceByDate(newDate).size());
    }

    @Test
    void savepointRecoveryShouldCommitValidRowsAndSkipInvalidRow() {
        Employee arjun = employeeService.getByCode("EMP-1001");
        Employee priya = employeeService.getByCode("EMP-1002");
        LocalDate date = LocalDate.of(2026, 12, 3);

        List<AttendanceRecord> mixed = List.of(
                new AttendanceRecord(arjun.getEmployeeId(), date, AttendanceRecord.AttendanceStatus.PRESENT,
                        LocalTime.of(9, 30), LocalTime.of(18, 0), new BigDecimal("8.50"), "Valid 1"),
                new AttendanceRecord(999999L, date, AttendanceRecord.AttendanceStatus.PRESENT,
                        LocalTime.of(9, 30), LocalTime.of(18, 0), new BigDecimal("8.50"), "Invalid FK"),
                new AttendanceRecord(priya.getEmployeeId(), date, AttendanceRecord.AttendanceStatus.REMOTE,
                        LocalTime.of(9, 30), LocalTime.of(18, 0), new BigDecimal("8.50"), "Valid 2")
        );

        BatchIngestResult result = attendanceService.batchIngestWithSavepointRecovery(mixed);
        assertEquals(3, result.totalSubmitted());
        assertEquals(2, result.succeeded());
        assertEquals(1, result.failed());
        assertEquals(2, attendanceService.getAttendanceByDate(date).size());
    }

    @Test
    void monthlyPayrollEngineShouldComputeProRataDeductionsAndEnforceIdempotency() {
        Employee kabir = employeeService.getByCode("EMP-1006"); // Base = 120000.00

        // Log 1 ABSENT + 1 HALF_DAY = 1.5 unpaid days in Dec 2026 -> 120000 / 22 * 1.5 = 8181.82
        attendanceService.batchIngestAtomic(List.of(
                new AttendanceRecord(kabir.getEmployeeId(), LocalDate.of(2026, 12, 2),
                        AttendanceRecord.AttendanceStatus.ABSENT, null, null, BigDecimal.ZERO, "Unplanned"),
                new AttendanceRecord(kabir.getEmployeeId(), LocalDate.of(2026, 12, 3),
                        AttendanceRecord.AttendanceStatus.HALF_DAY, LocalTime.of(9, 30), LocalTime.of(13, 30),
                        new BigDecimal("4.00"), "Half day")
        ));

        List<SalaryRecord> payroll = payrollService.runMonthlyPayroll(
                2026, 12, Map.of(kabir.getEmployeeId(), new BigDecimal("5000.00"))
        );
        assertEquals(9, payroll.size());

        SalaryRecord kabirSalary = payroll.stream()
                .filter(s -> s.getEmployeeId().equals(kabir.getEmployeeId()))
                .findFirst()
                .orElseThrow();

        // Base 120000 + Allowance 12000 (10%) + Bonus 5000 - Deduction 8181.82 = 128818.18 (computed by MySQL STORED column)
        assertEquals(0, new BigDecimal("8181.82").compareTo(kabirSalary.getDeductions()));
        assertEquals(0, new BigDecimal("128818.18").compareTo(kabirSalary.getNetSalary()));

        // Re-running payroll for the same period must fail atomically via composite UNIQUE constraint
        assertThrows(DuplicateRecordException.class, () -> payrollService.runMonthlyPayroll(2026, 12));
    }
}