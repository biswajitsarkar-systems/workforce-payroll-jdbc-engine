package io.github.biswajitsarkarsystems.workforce.service;

import io.github.biswajitsarkarsystems.workforce.dao.AttendanceDao;
import io.github.biswajitsarkarsystems.workforce.dao.EmployeeDao;
import io.github.biswajitsarkarsystems.workforce.dao.SalaryDao;
import io.github.biswajitsarkarsystems.workforce.exception.ValidationException;
import io.github.biswajitsarkarsystems.workforce.model.Employee;
import io.github.biswajitsarkarsystems.workforce.model.SalaryRecord;
import io.github.biswajitsarkarsystems.workforce.model.report.MonthlyAttendanceSummary;
import io.github.biswajitsarkarsystems.workforce.tx.TransactionManager;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public class PayrollService {

    private static final BigDecimal STANDARD_WORKING_DAYS = new BigDecimal("22");
    private static final BigDecimal DEFAULT_ALLOWANCE_RATE = new BigDecimal("0.10");
    private static final BigDecimal HALF_DAY_WEIGHT = new BigDecimal("0.5");

    private final TransactionManager txManager;
    private final EmployeeDao employeeDao;
    private final AttendanceDao attendanceDao;
    private final SalaryDao salaryDao;

    public PayrollService(
            TransactionManager txManager,
            EmployeeDao employeeDao,
            AttendanceDao attendanceDao,
            SalaryDao salaryDao
    ) {
        this.txManager = Objects.requireNonNull(txManager);
        this.employeeDao = Objects.requireNonNull(employeeDao);
        this.attendanceDao = Objects.requireNonNull(attendanceDao);
        this.salaryDao = Objects.requireNonNull(salaryDao);
    }

    public List<SalaryRecord> runMonthlyPayroll(int year, int month) {
        return runMonthlyPayroll(year, month, Collections.emptyMap());
    }

    /**
     * Generates and batch-inserts monthly salary records for all ACTIVE employees
     * in a single ACID transaction. Duplicate period runs fail atomically via
     * the composite UNIQUE(employee_id, pay_year, pay_month) constraint.
     */
    public List<SalaryRecord> runMonthlyPayroll(int year, int month, Map<Long, BigDecimal> bonusByEmployeeId) {
        validatePeriod(year, month);
        Map<Long, BigDecimal> bonuses = bonusByEmployeeId != null ? bonusByEmployeeId : Collections.emptyMap();

        return txManager.executeInTransaction(conn -> {
            List<Employee> activeEmployees = employeeDao.findAllActive(conn);
            if (activeEmployees.isEmpty()) {
                return List.of();
            }

            Map<Long, MonthlyAttendanceSummary> attendanceMap = attendanceDao.summarizeMonthlyAttendance(conn, year, month);
            List<SalaryRecord> batch = new ArrayList<>(activeEmployees.size());

            for (Employee emp : activeEmployees) {
                BigDecimal base = emp.getBaseMonthlySalary().setScale(2, RoundingMode.HALF_UP);
                BigDecimal allowances = base.multiply(DEFAULT_ALLOWANCE_RATE).setScale(2, RoundingMode.HALF_UP);
                BigDecimal bonus = bonuses.getOrDefault(emp.getEmployeeId(), BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);

                BigDecimal deductions = calculateAttendanceDeduction(base, attendanceMap.get(emp.getEmployeeId()));
                BigDecimal maxGross = base.add(allowances).add(bonus);
                if (deductions.compareTo(maxGross) > 0) {
                    deductions = maxGross;
                }

                batch.add(new SalaryRecord(
                        emp.getEmployeeId(),
                        year,
                        month,
                        base,
                        allowances,
                        bonus,
                        deductions,
                        SalaryRecord.PaymentStatus.GENERATED,
                        null
                ));
            }

            salaryDao.batchInsert(conn, batch);
            return salaryDao.findByPeriod(conn, year, month);
        });
    }

    public int disburseMonthlyPayroll(int year, int month, LocalDate paidOn) {
        validatePeriod(year, month);
        LocalDate effectiveDate = paidOn != null ? paidOn : LocalDate.now();
        return txManager.executeInTransaction(conn -> salaryDao.markPeriodAsPaid(conn, year, month, effectiveDate));
    }

    public List<SalaryRecord> getPayrollForPeriod(int year, int month) {
        validatePeriod(year, month);
        return txManager.executeReadOnly(conn -> salaryDao.findByPeriod(conn, year, month));
    }

    public List<SalaryRecord> getEmployeeSalaryHistory(long employeeId) {
        return txManager.executeReadOnly(conn -> salaryDao.findByEmployeeId(conn, employeeId));
    }

    private static BigDecimal calculateAttendanceDeduction(BigDecimal baseSalary, MonthlyAttendanceSummary summary) {
        if (summary == null) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        BigDecimal unpaidDays = BigDecimal.valueOf(summary.absentDays())
                .add(BigDecimal.valueOf(summary.halfDays()).multiply(HALF_DAY_WEIGHT));

        if (unpaidDays.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }

        BigDecimal dailyRate = baseSalary.divide(STANDARD_WORKING_DAYS, 6, RoundingMode.HALF_UP);
        return dailyRate.multiply(unpaidDays).setScale(2, RoundingMode.HALF_UP);
    }

    private static void validatePeriod(int year, int month) {
        if (year < 2000 || year > 2100) {
            throw new ValidationException("Pay year must be between 2000 and 2100.");
        }
        if (month < 1 || month > 12) {
            throw new ValidationException("Pay month must be between 1 and 12.");
        }
    }
}