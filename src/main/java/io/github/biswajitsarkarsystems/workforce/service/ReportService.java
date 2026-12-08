package io.github.biswajitsarkarsystems.workforce.service;

import io.github.biswajitsarkarsystems.workforce.dao.AnalyticsReportDao;
import io.github.biswajitsarkarsystems.workforce.exception.ValidationException;
import io.github.biswajitsarkarsystems.workforce.model.report.AttendanceDeductionReport;
import io.github.biswajitsarkarsystems.workforce.model.report.DepartmentPayrollSummary;
import io.github.biswajitsarkarsystems.workforce.model.report.OrgHierarchyNode;
import io.github.biswajitsarkarsystems.workforce.model.report.TopEarnerReport;
import io.github.biswajitsarkarsystems.workforce.tx.TransactionManager;

import java.util.List;
import java.util.Objects;

public class ReportService {

    private final TransactionManager txManager;
    private final AnalyticsReportDao reportDao;

    public ReportService(TransactionManager txManager, AnalyticsReportDao reportDao) {
        this.txManager = Objects.requireNonNull(txManager);
        this.reportDao = Objects.requireNonNull(reportDao);
    }

    public List<DepartmentPayrollSummary> getDepartmentPayrollSummary(int year, int month) {
        validatePeriod(year, month);
        return txManager.executeReadOnly(conn -> reportDao.getDepartmentPayrollSummary(conn, year, month));
    }

    public List<AttendanceDeductionReport> getAttendanceVsDeductions(int year, int month) {
        validatePeriod(year, month);
        return txManager.executeReadOnly(conn -> reportDao.getAttendanceVsDeductionReport(conn, year, month));
    }

    public List<TopEarnerReport> getTopEarnersPerDepartment(int year, int month, int topN) {
        validatePeriod(year, month);
        if (topN < 1) {
            throw new ValidationException("topN must be at least 1.");
        }
        return txManager.executeReadOnly(conn -> reportDao.getTopEarnersPerDepartment(conn, year, month, topN));
    }

    public List<OrgHierarchyNode> getOrganizationHierarchy() {
        return txManager.executeReadOnly(reportDao::getOrganizationHierarchy);
    }

    private static void validatePeriod(int year, int month) {
        if (year < 2000 || year > 2100 || month < 1 || month > 12) {
            throw new ValidationException("Invalid reporting period: " + year + "-" + month);
        }
    }
}