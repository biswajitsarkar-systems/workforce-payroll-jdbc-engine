package io.github.biswajitsarkarsystems.workforce;

import io.github.biswajitsarkarsystems.workforce.config.DataSourceProvider;
import io.github.biswajitsarkarsystems.workforce.dao.jdbc.JdbcAnalyticsReportDao;
import io.github.biswajitsarkarsystems.workforce.model.report.AttendanceDeductionReport;
import io.github.biswajitsarkarsystems.workforce.model.report.DepartmentPayrollSummary;
import io.github.biswajitsarkarsystems.workforce.model.report.OrgHierarchyNode;
import io.github.biswajitsarkarsystems.workforce.model.report.TopEarnerReport;
import io.github.biswajitsarkarsystems.workforce.service.ReportService;
import io.github.biswajitsarkarsystems.workforce.support.DatabaseTestSupport;
import io.github.biswajitsarkarsystems.workforce.tx.TransactionManager;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AnalyticsReportsIntegrationTest {

    private static DataSourceProvider pool;
    private static ReportService reportService;

    @BeforeAll
    static void initPool() {
        pool = DatabaseTestSupport.createTestPool();
        TransactionManager txManager = new TransactionManager(pool.getDataSource());
        reportService = new ReportService(txManager, new JdbcAnalyticsReportDao());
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
    void departmentPayrollSummaryShouldIncludeEmptyDepartmentsViaLeftJoin() {
        List<DepartmentPayrollSummary> summaries = reportService.getDepartmentPayrollSummary(2026, 11);
        assertEquals(5, summaries.size());

        DepartmentPayrollSummary rnd = summaries.stream()
                .filter(d -> "RND".equals(d.deptCode()))
                .findFirst()
                .orElseThrow();
        assertEquals("VACANT", rnd.departmentHead());
        assertEquals(0, rnd.headcount());
        assertEquals(0, BigDecimal.ZERO.compareTo(rnd.totalNetPayroll()));

        DepartmentPayrollSummary eng = summaries.get(0);
        assertEquals("ENG", eng.deptCode());
        assertEquals(4, eng.headcount());
        assertEquals("Priya Chatterjee", eng.departmentHead());
    }

    @Test
    void attendanceVsDeductionsShouldCorrelateAbsencesWithDeductions() {
        List<AttendanceDeductionReport> report = reportService.getAttendanceVsDeductions(2026, 11);
        assertEquals(9, report.size());

        AttendanceDeductionReport diya = report.stream()
                .filter(r -> "EMP-1009".equals(r.empCode()))
                .findFirst()
                .orElseThrow();
        assertEquals(2, diya.absentDays());
        assertEquals(0, new BigDecimal("60.00").compareTo(diya.attendancePct()));
        assertEquals(0, new BigDecimal("8181.82").compareTo(diya.salaryDeductions()));

        AttendanceDeductionReport arjun = report.stream()
                .filter(r -> "EMP-1001".equals(r.empCode()))
                .findFirst()
                .orElseThrow();
        assertEquals(0, new BigDecimal("100.00").compareTo(arjun.attendancePct()));
        assertEquals(0, BigDecimal.ZERO.compareTo(arjun.salaryDeductions()));
    }

    @Test
    void topEarnersPerDepartmentShouldRankWithDenseRankAndWindowAvg() {
        List<TopEarnerReport> top = reportService.getTopEarnersPerDepartment(2026, 11, 2);

        List<TopEarnerReport> engTop = top.stream()
                .filter(r -> "ENG".equals(r.deptCode()))
                .toList();
        assertEquals(2, engTop.size());
        assertEquals("EMP-1001", engTop.get(0).empCode());
        assertEquals(1, engTop.get(0).deptRank());
        assertEquals("EMP-1002", engTop.get(1).empCode());
        assertEquals(2, engTop.get(1).deptRank());

        BigDecimal expectedVariance = engTop.get(0).netSalary().subtract(engTop.get(0).deptAvgNet());
        assertEquals(0, expectedVariance.compareTo(engTop.get(0).varianceFromDeptAvg()));
    }

    @Test
    void organizationHierarchyShouldResolveManagerSelfJoinAndDeptHeads() {
        List<OrgHierarchyNode> hierarchy = reportService.getOrganizationHierarchy();
        assertEquals(9, hierarchy.size());

        OrgHierarchyNode arjun = hierarchy.stream()
                .filter(n -> "EMP-1001".equals(n.empCode()))
                .findFirst()
                .orElseThrow();
        assertEquals("TOP-LEVEL", arjun.managerCode());

        OrgHierarchyNode kabir = hierarchy.stream()
                .filter(n -> "EMP-1006".equals(n.empCode()))
                .findFirst()
                .orElseThrow();
        assertEquals("EMP-1002", kabir.managerCode());
        assertEquals("Priya Chatterjee", kabir.managerName());

        long deptHeadCount = hierarchy.stream().filter(OrgHierarchyNode::departmentHead).count();
        assertEquals(4, deptHeadCount);
        assertTrue(hierarchy.stream().anyMatch(n -> "EMP-1002".equals(n.empCode()) && n.departmentHead()));
    }
}