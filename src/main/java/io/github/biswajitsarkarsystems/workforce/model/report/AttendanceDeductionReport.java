package io.github.biswajitsarkarsystems.workforce.model.report;

import java.math.BigDecimal;

public record AttendanceDeductionReport(
        String empCode,
        String employeeName,
        String deptCode,
        int loggedDays,
        int fullPresentDays,
        int halfDays,
        int absentDays,
        BigDecimal attendancePct,
        BigDecimal salaryDeductions,
        BigDecimal netSalary
) {
}