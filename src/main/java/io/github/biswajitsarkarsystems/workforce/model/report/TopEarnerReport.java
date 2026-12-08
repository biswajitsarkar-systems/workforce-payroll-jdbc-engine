package io.github.biswajitsarkarsystems.workforce.model.report;

import java.math.BigDecimal;

public record TopEarnerReport(
        String deptCode,
        String deptName,
        int deptRank,
        String empCode,
        String employeeName,
        String jobTitle,
        BigDecimal netSalary,
        BigDecimal deptAvgNet,
        BigDecimal varianceFromDeptAvg
) {
}