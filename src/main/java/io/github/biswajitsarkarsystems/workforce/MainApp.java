package io.github.biswajitsarkarsystems.workforce;

import io.github.biswajitsarkarsystems.workforce.cli.ConsoleMenu;
import io.github.biswajitsarkarsystems.workforce.config.DataSourceProvider;
import io.github.biswajitsarkarsystems.workforce.config.DatabaseConfig;
import io.github.biswajitsarkarsystems.workforce.dao.AnalyticsReportDao;
import io.github.biswajitsarkarsystems.workforce.dao.AttendanceDao;
import io.github.biswajitsarkarsystems.workforce.dao.DepartmentDao;
import io.github.biswajitsarkarsystems.workforce.dao.EmployeeDao;
import io.github.biswajitsarkarsystems.workforce.dao.SalaryDao;
import io.github.biswajitsarkarsystems.workforce.dao.jdbc.JdbcAnalyticsReportDao;
import io.github.biswajitsarkarsystems.workforce.dao.jdbc.JdbcAttendanceDao;
import io.github.biswajitsarkarsystems.workforce.dao.jdbc.JdbcDepartmentDao;
import io.github.biswajitsarkarsystems.workforce.dao.jdbc.JdbcEmployeeDao;
import io.github.biswajitsarkarsystems.workforce.dao.jdbc.JdbcSalaryDao;
import io.github.biswajitsarkarsystems.workforce.service.AttendanceService;
import io.github.biswajitsarkarsystems.workforce.service.DepartmentService;
import io.github.biswajitsarkarsystems.workforce.service.EmployeeService;
import io.github.biswajitsarkarsystems.workforce.service.PayrollService;
import io.github.biswajitsarkarsystems.workforce.service.ReportService;
import io.github.biswajitsarkarsystems.workforce.tx.TransactionManager;

import java.util.Arrays;

public class MainApp {

    public static void main(String[] args) {
        boolean demoMode = Arrays.stream(args).anyMatch("--demo"::equalsIgnoreCase);

        DatabaseConfig config = DatabaseConfig.loadDefault();
        try (DataSourceProvider pool = new DataSourceProvider(config)) {
            TransactionManager txManager = new TransactionManager(pool.getDataSource());

            DepartmentDao departmentDao = new JdbcDepartmentDao();
            EmployeeDao employeeDao = new JdbcEmployeeDao();
            AttendanceDao attendanceDao = new JdbcAttendanceDao();
            SalaryDao salaryDao = new JdbcSalaryDao();
            AnalyticsReportDao reportDao = new JdbcAnalyticsReportDao();

            DepartmentService departmentService = new DepartmentService(txManager, departmentDao, employeeDao);
            EmployeeService employeeService = new EmployeeService(txManager, employeeDao, departmentDao);
            AttendanceService attendanceService = new AttendanceService(txManager, attendanceDao);
            PayrollService payrollService = new PayrollService(txManager, employeeDao, attendanceDao, salaryDao);
            ReportService reportService = new ReportService(txManager, reportDao);

            ConsoleMenu menu = new ConsoleMenu(
                    pool,
                    departmentService,
                    employeeService,
                    attendanceService,
                    payrollService,
                    reportService
            );

            if (demoMode) {
                menu.runDemoShowcase();
            } else {
                menu.startInteractive();
            }
        }
    }
}