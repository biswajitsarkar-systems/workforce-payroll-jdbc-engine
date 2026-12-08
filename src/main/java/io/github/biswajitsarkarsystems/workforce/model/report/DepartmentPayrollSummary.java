package io.github.biswajitsarkarsystems.workforce.model.report;

import java.math.BigDecimal;

public record DepartmentPayrollSummary(
        String deptCode,
        String deptName,
        String departmentHead,
        int headcount,
        BigDecimal totalGrossPayroll,
        BigDecimal totalDeductions,
        BigDecimal totalNetPayroll,
        BigDecimal annualBudget,
        BigDecimal annualizedBudgetUtilizationPct
) {
}