package io.github.biswajitsarkarsystems.workforce.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public class Employee {

    public enum EmploymentStatus {
        ACTIVE, ON_LEAVE, TERMINATED
    }

    private Long employeeId;
    private String empCode;
    private String firstName;
    private String lastName;
    private String email;
    private String jobTitle;
    private LocalDate hireDate;
    private EmploymentStatus employmentStatus;
    private BigDecimal baseMonthlySalary;
    private Long departmentId;
    private Long managerId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public Employee() {
        this.employmentStatus = EmploymentStatus.ACTIVE;
    }

    public Employee(
            String empCode,
            String firstName,
            String lastName,
            String email,
            String jobTitle,
            LocalDate hireDate,
            BigDecimal baseMonthlySalary,
            Long departmentId,
            Long managerId
    ) {
        this.empCode = empCode;
        this.firstName = firstName;
        this.lastName = lastName;
        this.email = email;
        this.jobTitle = jobTitle;
        this.hireDate = hireDate;
        this.employmentStatus = EmploymentStatus.ACTIVE;
        this.baseMonthlySalary = baseMonthlySalary;
        this.departmentId = departmentId;
        this.managerId = managerId;
    }

    public String getFullName() {
        return firstName + " " + lastName;
    }

    public Long getEmployeeId() {
        return employeeId;
    }

    public void setEmployeeId(Long employeeId) {
        this.employeeId = employeeId;
    }

    public String getEmpCode() {
        return empCode;
    }

    public void setEmpCode(String empCode) {
        this.empCode = empCode;
    }

    public String getFirstName() {
        return firstName;
    }

    public void setFirstName(String firstName) {
        this.firstName = firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public void setLastName(String lastName) {
        this.lastName = lastName;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getJobTitle() {
        return jobTitle;
    }

    public void setJobTitle(String jobTitle) {
        this.jobTitle = jobTitle;
    }

    public LocalDate getHireDate() {
        return hireDate;
    }

    public void setHireDate(LocalDate hireDate) {
        this.hireDate = hireDate;
    }

    public EmploymentStatus getEmploymentStatus() {
        return employmentStatus;
    }

    public void setEmploymentStatus(EmploymentStatus employmentStatus) {
        this.employmentStatus = employmentStatus;
    }

    public BigDecimal getBaseMonthlySalary() {
        return baseMonthlySalary;
    }

    public void setBaseMonthlySalary(BigDecimal baseMonthlySalary) {
        this.baseMonthlySalary = baseMonthlySalary;
    }

    public Long getDepartmentId() {
        return departmentId;
    }

    public void setDepartmentId(Long departmentId) {
        this.departmentId = departmentId;
    }

    public Long getManagerId() {
        return managerId;
    }

    public void setManagerId(Long managerId) {
        this.managerId = managerId;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }

    @Override
    public String toString() {
        return "Employee{id=" + employeeId + ", code='" + empCode + "', name='" + getFullName() + "'}";
    }
}