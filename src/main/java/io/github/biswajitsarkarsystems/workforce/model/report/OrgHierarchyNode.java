package io.github.biswajitsarkarsystems.workforce.model.report;

public record OrgHierarchyNode(
        String empCode,
        String employeeName,
        String jobTitle,
        String deptName,
        String managerCode,
        String managerName,
        boolean departmentHead
) {
}