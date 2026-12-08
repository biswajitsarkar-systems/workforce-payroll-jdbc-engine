package io.github.biswajitsarkarsystems.workforce.cli;

import io.github.biswajitsarkarsystems.workforce.config.DataSourceProvider;
import io.github.biswajitsarkarsystems.workforce.config.PoolMetrics;
import io.github.biswajitsarkarsystems.workforce.model.AttendanceRecord;
import io.github.biswajitsarkarsystems.workforce.model.Department;
import io.github.biswajitsarkarsystems.workforce.model.Employee;
import io.github.biswajitsarkarsystems.workforce.model.SalaryRecord;
import io.github.biswajitsarkarsystems.workforce.model.report.AttendanceDeductionReport;
import io.github.biswajitsarkarsystems.workforce.model.report.BatchIngestResult;
import io.github.biswajitsarkarsystems.workforce.model.report.DepartmentPayrollSummary;
import io.github.biswajitsarkarsystems.workforce.model.report.OrgHierarchyNode;
import io.github.biswajitsarkarsystems.workforce.model.report.TopEarnerReport;
import io.github.biswajitsarkarsystems.workforce.service.AttendanceService;
import io.github.biswajitsarkarsystems.workforce.service.DepartmentService;
import io.github.biswajitsarkarsystems.workforce.service.EmployeeService;
import io.github.biswajitsarkarsystems.workforce.service.PayrollService;
import io.github.biswajitsarkarsystems.workforce.service.ReportService;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;

public class ConsoleMenu {

    private final DataSourceProvider dataSourceProvider;
    private final DepartmentService departmentService;
    private final EmployeeService employeeService;
    private final AttendanceService attendanceService;
    private final PayrollService payrollService;
    private final ReportService reportService;
    private final Scanner scanner;

    public ConsoleMenu(
            DataSourceProvider dataSourceProvider,
            DepartmentService departmentService,
            EmployeeService employeeService,
            AttendanceService attendanceService,
            PayrollService payrollService,
            ReportService reportService
    ) {
        this.dataSourceProvider = dataSourceProvider;
        this.departmentService = departmentService;
        this.employeeService = employeeService;
        this.attendanceService = attendanceService;
        this.payrollService = payrollService;
        this.reportService = reportService;
        this.scanner = new Scanner(System.in);
    }

    public void runDemoShowcase() {
        TablePrinter.printBanner("ENTERPRISE WORKFORCE & PAYROLL JDBC ENGINE — LIVE DEMO SHOWCASE");
        printPoolHealth();
        printDepartments();
        printEmployees();
        printDepartmentPayrollReport(2026, 11);
        printAttendanceVsDeductionReport(2026, 11);
        printTopEarnersReport(2026, 11, 2);
        printOrgHierarchyReport();
        printPoolHealth();
        System.out.println("\nDemo showcase completed cleanly.");
    }

    public void startInteractive() {
        TablePrinter.printBanner("ENTERPRISE WORKFORCE & PAYROLL JDBC ENGINE (MySQL 8 + HikariCP)");
        printPoolHealth();

        boolean running = true;
        while (running) {
            System.out.println("""
                    
                    ================ MAIN MENU ================
                    1. Department Management
                    2. Employee CRUD & Atomic Transfer
                    3. Attendance Logging & Batch Operations
                    4. Monthly Payroll Engine
                    5. Analytical SQL Reports (JOINs / CTE / Window)
                    6. HikariCP Connection Pool Health & Metrics
                    7. Run Full Screenshot Demo Showcase (Nov 2026)
                    0. Exit
                    ===========================================
                    """);
            String choice = readLine("Select option: ");
            try {
                switch (choice) {
                    case "1" -> handleDepartmentMenu();
                    case "2" -> handleEmployeeMenu();
                    case "3" -> handleAttendanceMenu();
                    case "4" -> handlePayrollMenu();
                    case "5" -> handleReportsMenu();
                    case "6" -> printPoolHealth();
                    case "7" -> runDemoShowcase();
                    case "0" -> {
                        running = false;
                        System.out.println("Shutting down Workforce & Payroll JDBC Engine...");
                    }
                    default -> System.out.println("Invalid option. Choose 0-7.");
                }
            } catch (Exception ex) {
                System.out.println("[ERROR] " + ex.getClass().getSimpleName() + ": " + ex.getMessage());
            }
        }
    }

    private void handleDepartmentMenu() {
        System.out.println("""
                
                --- Department Management ---
                1. List All Departments
                2. Create New Department
                3. Assign Department Head (Atomic TX)
                4. Delete Department
                0. Back
                """);
        switch (readLine("Choice: ")) {
            case "1" -> printDepartments();
            case "2" -> {
                String code = readLine("Dept Code (e.g. FIN): ").toUpperCase();
                String name = readLine("Dept Name: ");
                String loc = readLine("Location: ");
                BigDecimal budget = new BigDecimal(readLine("Annual Budget (e.g. 9000000.00): "));
                Department saved = departmentService.createDepartment(new Department(code, name, loc, budget));
                System.out.println("Created department with ID = " + saved.getDepartmentId());
            }
            case "3" -> {
                long deptId = Long.parseLong(readLine("Department ID: "));
                long empId = Long.parseLong(readLine("Employee ID (must belong to dept): "));
                departmentService.assignDepartmentHead(deptId, empId);
                System.out.println("Department head updated atomically.");
            }
            case "4" -> {
                long deptId = Long.parseLong(readLine("Department ID to delete: "));
                departmentService.deleteDepartment(deptId);
                System.out.println("Department deleted.");
            }
            case "0" -> { }
            default -> System.out.println("Invalid option.");
        }
    }

    private void handleEmployeeMenu() {
        System.out.println("""
                
                --- Employee CRUD & Transfer ---
                1. List All Employees
                2. Create Employee
                3. Transfer Employee (Multi-Table Atomic TX)
                4. Update Employment Status
                5. Delete Employee
                0. Back
                """);
        switch (readLine("Choice: ")) {
            case "1" -> printEmployees();
            case "2" -> {
                String code = readLine("Emp Code (e.g. EMP-1010): ").toUpperCase();
                String first = readLine("First Name: ");
                String last = readLine("Last Name: ");
                String email = readLine("Email: ");
                String title = readLine("Job Title: ");
                LocalDate hireDate = LocalDate.parse(readLine("Hire Date (YYYY-MM-DD): "));
                BigDecimal salary = new BigDecimal(readLine("Base Monthly Salary: "));
                long deptId = Long.parseLong(readLine("Department ID: "));
                String mgrInput = readLine("Manager ID (leave blank for none): ");
                Long managerId = mgrInput.isBlank() ? null : Long.parseLong(mgrInput);

                Employee emp = new Employee(code, first, last, email, title, hireDate, salary, deptId, managerId);
                Employee saved = employeeService.createEmployee(emp);
                System.out.println("Created employee with ID = " + saved.getEmployeeId());
            }
            case "3" -> {
                long empId = Long.parseLong(readLine("Employee ID: "));
                long targetDeptId = Long.parseLong(readLine("Target Department ID: "));
                String mgrInput = readLine("New Manager ID (blank for NULL): ");
                Long newManagerId = mgrInput.isBlank() ? null : Long.parseLong(mgrInput);
                employeeService.transferEmployee(empId, targetDeptId, newManagerId);
                System.out.println("Employee transferred atomically.");
            }
            case "4" -> {
                long empId = Long.parseLong(readLine("Employee ID: "));
                Employee.EmploymentStatus status = Employee.EmploymentStatus.valueOf(
                        readLine("Status (ACTIVE / ON_LEAVE / TERMINATED): ").toUpperCase()
                );
                employeeService.updateStatus(empId, status);
                System.out.println("Employment status updated.");
            }
            case "5" -> {
                long empId = Long.parseLong(readLine("Employee ID to delete: "));
                employeeService.deleteEmployee(empId);
                System.out.println("Employee deleted.");
            }
            case "0" -> { }
            default -> System.out.println("Invalid option.");
        }
    }

    private void handleAttendanceMenu() {
        System.out.println("""
                
                --- Attendance & JDBC Batch Operations ---
                1. View Attendance by Date
                2. Log Single Attendance Record
                3. Batch Ingest Full Day for All Active Employees (Atomic executeBatch)
                4. Savepoint Partial Recovery Demo (Valid + Invalid Rows)
                0. Back
                """);
        switch (readLine("Choice: ")) {
            case "1" -> {
                LocalDate date = LocalDate.parse(readLine("Work Date (YYYY-MM-DD, e.g. 2026-11-02): "));
                List<AttendanceRecord> logs = attendanceService.getAttendanceByDate(date);
                List<List<String>> rows = new ArrayList<>();
                for (AttendanceRecord r : logs) {
                    rows.add(List.of(
                            String.valueOf(r.getAttendanceId()),
                            String.valueOf(r.getEmployeeId()),
                            r.getWorkDate().toString(),
                            r.getStatus().name(),
                            String.valueOf(r.getCheckInTime()),
                            String.valueOf(r.getCheckOutTime()),
                            r.getHoursWorked().toPlainString()
                    ));
                }
                TablePrinter.printTable(
                        "Attendance Logs for " + date,
                        List.of("ID", "EmpID", "Date", "Status", "Check-In", "Check-Out", "Hours"),
                        rows
                );
            }
            case "2" -> {
                long empId = Long.parseLong(readLine("Employee ID: "));
                LocalDate date = LocalDate.parse(readLine("Work Date (YYYY-MM-DD): "));
                AttendanceRecord.AttendanceStatus status = AttendanceRecord.AttendanceStatus.valueOf(
                        readLine("Status (PRESENT / ABSENT / HALF_DAY / LEAVE / REMOTE): ").toUpperCase()
                );
                LocalTime in = (status == AttendanceRecord.AttendanceStatus.ABSENT || status == AttendanceRecord.AttendanceStatus.LEAVE)
                        ? null : LocalTime.of(9, 30);
                LocalTime out = switch (status) {
                    case PRESENT, REMOTE -> LocalTime.of(18, 0);
                    case HALF_DAY -> LocalTime.of(13, 30);
                    default -> null;
                };
                BigDecimal hours = switch (status) {
                    case PRESENT, REMOTE -> new BigDecimal("8.50");
                    case HALF_DAY -> new BigDecimal("4.00");
                    default -> BigDecimal.ZERO;
                };
                AttendanceRecord saved = attendanceService.recordAttendance(
                        new AttendanceRecord(empId, date, status, in, out, hours, "Logged via CLI")
                );
                System.out.println("Attendance saved with ID = " + saved.getAttendanceId());
            }
            case "3" -> {
                LocalDate date = LocalDate.parse(readLine("Target Work Date (YYYY-MM-DD, e.g. 2026-12-01): "));
                List<Employee> employees = employeeService.listAll();
                List<AttendanceRecord> batch = new ArrayList<>();
                for (Employee e : employees) {
                    if (e.getEmploymentStatus() == Employee.EmploymentStatus.ACTIVE) {
                        batch.add(new AttendanceRecord(
                                e.getEmployeeId(), date, AttendanceRecord.AttendanceStatus.PRESENT,
                                LocalTime.of(9, 30), LocalTime.of(18, 0), new BigDecimal("8.50"), "Batch CLI import"
                        ));
                    }
                }
                int count = attendanceService.batchIngestAtomic(batch);
                System.out.println("Atomic JDBC batch insert committed: " + count + " attendance rows.");
            }
            case "4" -> {
                LocalDate date = LocalDate.parse(readLine("Target Work Date (YYYY-MM-DD, e.g. 2026-12-02): "));
                List<Employee> employees = employeeService.listAll();
                if (employees.isEmpty()) {
                    System.out.println("No employees available.");
                    return;
                }
                long validEmpId = employees.get(0).getEmployeeId();
                List<AttendanceRecord> mixed = List.of(
                        new AttendanceRecord(validEmpId, date, AttendanceRecord.AttendanceStatus.PRESENT,
                                LocalTime.of(9, 30), LocalTime.of(18, 0), new BigDecimal("8.50"), "Valid row"),
                        new AttendanceRecord(999999L, date, AttendanceRecord.AttendanceStatus.PRESENT,
                                LocalTime.of(9, 30), LocalTime.of(18, 0), new BigDecimal("8.50"), "Invalid FK row")
                );
                BatchIngestResult result = attendanceService.batchIngestWithSavepointRecovery(mixed);
                System.out.printf("Savepoint Batch Result -> submitted=%d, succeeded=%d, failed=%d%n",
                        result.totalSubmitted(), result.succeeded(), result.failed());
                result.failureDetails().forEach(msg -> System.out.println("  [ROLLED BACK TO SAVEPOINT] " + msg));
            }
            case "0" -> { }
            default -> System.out.println("Invalid option.");
        }
    }

    private void handlePayrollMenu() {
        System.out.println("""
                
                --- Monthly Payroll Engine ---
                1. View Payroll for Period (Year/Month)
                2. Run Atomic Monthly Payroll Generation (Batch INSERT)
                3. Disburse / Mark Period as PAID
                0. Back
                """);
        switch (readLine("Choice: ")) {
            case "1" -> {
                int year = Integer.parseInt(readLine("Year (e.g. 2026): "));
                int month = Integer.parseInt(readLine("Month (1-12, e.g. 11): "));
                printPayrollRecords(year, month, payrollService.getPayrollForPeriod(year, month));
            }
            case "2" -> {
                int year = Integer.parseInt(readLine("Year (e.g. 2026): "));
                int month = Integer.parseInt(readLine("Month (1-12, e.g. 12): "));
                List<SalaryRecord> generated = payrollService.runMonthlyPayroll(year, month);
                System.out.println("Atomic payroll batch committed for " + generated.size() + " active employees.");
                printPayrollRecords(year, month, generated);
            }
            case "3" -> {
                int year = Integer.parseInt(readLine("Year (e.g. 2026): "));
                int month = Integer.parseInt(readLine("Month (1-12): "));
                int updated = payrollService.disburseMonthlyPayroll(year, month, LocalDate.now());
                System.out.println("Marked " + updated + " salary records as PAID.");
            }
            case "0" -> { }
            default -> System.out.println("Invalid option.");
        }
    }

    private void handleReportsMenu() {
        System.out.println("""
                
                --- Analytical SQL Reports ---
                1. Department Payroll Summary (LEFT JOIN + Budget Utilization)
                2. Attendance % vs Salary Deductions (INNER + LEFT JOIN)
                3. Top Earners per Department (CTE + DENSE_RANK Window Function)
                4. Organization Reporting Hierarchy (SELF JOIN)
                0. Back
                """);
        switch (readLine("Choice: ")) {
            case "1" -> {
                int year = Integer.parseInt(readLine("Year (e.g. 2026): "));
                int month = Integer.parseInt(readLine("Month (1-12, e.g. 11): "));
                printDepartmentPayrollReport(year, month);
            }
            case "2" -> {
                int year = Integer.parseInt(readLine("Year (e.g. 2026): "));
                int month = Integer.parseInt(readLine("Month (1-12, e.g. 11): "));
                printAttendanceVsDeductionReport(year, month);
            }
            case "3" -> {
                int year = Integer.parseInt(readLine("Year (e.g. 2026): "));
                int month = Integer.parseInt(readLine("Month (1-12, e.g. 11): "));
                int topN = Integer.parseInt(readLine("Top N per department (e.g. 2): "));
                printTopEarnersReport(year, month, topN);
            }
            case "4" -> printOrgHierarchyReport();
            case "0" -> { }
            default -> System.out.println("Invalid option.");
        }
    }

    private void printPoolHealth() {
        boolean healthy = dataSourceProvider.isHealthy();
        PoolMetrics metrics = dataSourceProvider.getPoolMetrics();
        System.out.println("[DB HEALTH] status=" + (healthy ? "UP" : "DOWN") + " | " + metrics.formattedSummary());
    }

    private void printDepartments() {
        List<Department> list = departmentService.listAll();
        List<List<String>> rows = new ArrayList<>();
        for (Department d : list) {
            rows.add(List.of(
                    String.valueOf(d.getDepartmentId()),
                    d.getDeptCode(),
                    d.getDeptName(),
                    d.getLocation(),
                    d.getAnnualBudget().toPlainString(),
                    d.getHeadEmployeeId() != null ? String.valueOf(d.getHeadEmployeeId()) : "VACANT"
            ));
        }
        TablePrinter.printTable(
                "Departments (3NF Master Table)",
                List.of("ID", "Code", "Department Name", "Location", "Annual Budget", "Head EmpID"),
                rows
        );
    }

    private void printEmployees() {
        List<Employee> list = employeeService.listAll();
        List<List<String>> rows = new ArrayList<>();
        for (Employee e : list) {
            rows.add(List.of(
                    String.valueOf(e.getEmployeeId()),
                    e.getEmpCode(),
                    e.getFullName(),
                    e.getJobTitle(),
                    e.getEmploymentStatus().name(),
                    e.getBaseMonthlySalary().toPlainString(),
                    String.valueOf(e.getDepartmentId()),
                    e.getManagerId() != null ? String.valueOf(e.getManagerId()) : "TOP"
            ));
        }
        TablePrinter.printTable(
                "Employees Directory",
                List.of("ID", "Code", "Full Name", "Job Title", "Status", "Base Salary", "DeptID", "MgrID"),
                rows
        );
    }

    private void printPayrollRecords(int year, int month, List<SalaryRecord> records) {
        List<List<String>> rows = new ArrayList<>();
        for (SalaryRecord s : records) {
            rows.add(List.of(
                    String.valueOf(s.getSalaryId()),
                    String.valueOf(s.getEmployeeId()),
                    s.getBaseSalary().toPlainString(),
                    s.getAllowances().toPlainString(),
                    s.getBonus().toPlainString(),
                    s.getDeductions().toPlainString(),
                    s.getNetSalary().toPlainString(),
                    s.getPaymentStatus().name()
            ));
        }
        TablePrinter.printTable(
                String.format("Salary Records (%d-%02d) — net_salary via MySQL STORED Generated Column", year, month),
                List.of("SalID", "EmpID", "Base", "Allowances", "Bonus", "Deductions", "Net Salary", "Status"),
                rows
        );
    }

    private void printDepartmentPayrollReport(int year, int month) {
        List<DepartmentPayrollSummary> list = reportService.getDepartmentPayrollSummary(year, month);
        List<List<String>> rows = new ArrayList<>();
        for (DepartmentPayrollSummary r : list) {
            rows.add(List.of(
                    r.deptCode(),
                    r.deptName(),
                    r.departmentHead(),
                    String.valueOf(r.headcount()),
                    r.totalGrossPayroll().toPlainString(),
                    r.totalDeductions().toPlainString(),
                    r.totalNetPayroll().toPlainString(),
                    r.annualizedBudgetUtilizationPct().toPlainString() + "%"
            ));
        }
        TablePrinter.printTable(
                String.format("Report 1: Department Payroll Summary (%d-%02d) [LEFT JOIN + Aggregation]", year, month),
                List.of("Code", "Department", "Dept Head", "Headcount", "Gross", "Deductions", "Net Payroll", "Budget Used"),
                rows
        );
    }

    private void printAttendanceVsDeductionReport(int year, int month) {
        List<AttendanceDeductionReport> list = reportService.getAttendanceVsDeductions(year, month);
        List<List<String>> rows = new ArrayList<>();
        for (AttendanceDeductionReport r : list) {
            rows.add(List.of(
                    r.empCode(),
                    r.employeeName(),
                    r.deptCode(),
                    String.valueOf(r.loggedDays()),
                    String.valueOf(r.fullPresentDays()),
                    String.valueOf(r.halfDays()),
                    String.valueOf(r.absentDays()),
                    r.attendancePct().toPlainString() + "%",
                    r.salaryDeductions().toPlainString(),
                    r.netSalary().toPlainString()
            ));
        }
        TablePrinter.printTable(
                String.format("Report 2: Attendance %% vs Salary Deductions (%d-%02d) [INNER + LEFT JOIN]", year, month),
                List.of("Code", "Employee", "Dept", "Logged", "Present", "Half", "Absent", "Attend %", "Deduction", "Net Salary"),
                rows
        );
    }

    private void printTopEarnersReport(int year, int month, int topN) {
        List<TopEarnerReport> list = reportService.getTopEarnersPerDepartment(year, month, topN);
        List<List<String>> rows = new ArrayList<>();
        for (TopEarnerReport r : list) {
            rows.add(List.of(
                    r.deptCode(),
                    "#" + r.deptRank(),
                    r.empCode(),
                    r.employeeName(),
                    r.jobTitle(),
                    r.netSalary().toPlainString(),
                    r.deptAvgNet().toPlainString(),
                    r.varianceFromDeptAvg().toPlainString()
            ));
        }
        TablePrinter.printTable(
                String.format("Report 3: Top %d Earners per Department (%d-%02d) [CTE + DENSE_RANK() + AVG() OVER]", topN, year, month),
                List.of("Dept", "Rank", "EmpCode", "Employee", "Job Title", "Net Salary", "Dept Avg", "Variance"),
                rows
        );
    }

    private void printOrgHierarchyReport() {
        List<OrgHierarchyNode> list = reportService.getOrganizationHierarchy();
        List<List<String>> rows = new ArrayList<>();
        for (OrgHierarchyNode r : list) {
            rows.add(List.of(
                    r.empCode(),
                    r.employeeName(),
                    r.jobTitle(),
                    r.deptName(),
                    r.managerCode(),
                    r.managerName(),
                    r.departmentHead() ? "YES" : "NO"
            ));
        }
        TablePrinter.printTable(
                "Report 4: Organization Reporting Hierarchy [SELF JOIN on employees.manager_id]",
                List.of("EmpCode", "Employee", "Job Title", "Department", "MgrCode", "Manager Name", "Dept Head"),
                rows
        );
    }

    private String readLine(String prompt) {
        System.out.print(prompt);
        return scanner.nextLine().trim();
    }
}