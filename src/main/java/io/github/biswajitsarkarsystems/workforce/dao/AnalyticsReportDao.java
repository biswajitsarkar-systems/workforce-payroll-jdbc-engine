package io.github.biswajitsarkarsystems.workforce.dao;

import io.github.biswajitsarkarsystems.workforce.model.report.AttendanceDeductionReport;
import io.github.biswajitsarkarsystems.workforce.model.report.DepartmentPayrollSummary;
import io.github.biswajitsarkarsystems.workforce.model.report.OrgHierarchyNode;
import io.github.biswajitsarkarsystems.workforce.model.report.TopEarnerReport;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;

public interface AnalyticsReportDao {

    List<DepartmentPayrollSummary> getDepartmentPayrollSummary(Connection conn, int year, int month) throws SQLException;

    List<AttendanceDeductionReport> getAttendanceVsDeductionReport(Connection conn, int year, int month) throws SQLException;

    List<TopEarnerReport> getTopEarnersPerDepartment(Connection conn, int year, int month, int topN) throws SQLException;

    List<OrgHierarchyNode> getOrganizationHierarchy(Connection conn) throws SQLException;
}