package io.github.biswajitsarkarsystems.workforce.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public class SalaryRecord {

    public enum PaymentStatus {
        GENERATED, PROCESSED, PAID, ON_HOLD
    }

    private Long salaryId;
    private Long employeeId;
    private int payYear;
    private int payMonth;
    private BigDecimal baseSalary;
    private BigDecimal allowances;
    private BigDecimal bonus;
    private BigDecimal deductions;
    private BigDecimal netSalary;
    private PaymentStatus paymentStatus;
    private LocalDate paidOn;
    private LocalDateTime createdAt;

    public SalaryRecord() {
        this.allowances = BigDecimal.ZERO;
        this.bonus = BigDecimal.ZERO;
        this.deductions = BigDecimal.ZERO;
        this.paymentStatus = PaymentStatus.GENERATED;
    }

    public SalaryRecord(
            Long employeeId,
            int payYear,
            int payMonth,
            BigDecimal baseSalary,
            BigDecimal allowances,
            BigDecimal bonus,
            BigDecimal deductions,
            PaymentStatus paymentStatus,
            LocalDate paidOn
    ) {
        this.employeeId = employeeId;
        this.payYear = payYear;
        this.payMonth = payMonth;
        this.baseSalary = baseSalary;
        this.allowances = allowances != null ? allowances : BigDecimal.ZERO;
        this.bonus = bonus != null ? bonus : BigDecimal.ZERO;
        this.deductions = deductions != null ? deductions : BigDecimal.ZERO;
        this.netSalary = this.baseSalary.add(this.allowances).add(this.bonus).subtract(this.deductions);
        this.paymentStatus = paymentStatus != null ? paymentStatus : PaymentStatus.GENERATED;
        this.paidOn = paidOn;
    }

    public Long getSalaryId() {
        return salaryId;
    }

    public void setSalaryId(Long salaryId) {
        this.salaryId = salaryId;
    }

    public Long getEmployeeId() {
        return employeeId;
    }

    public void setEmployeeId(Long employeeId) {
        this.employeeId = employeeId;
    }

    public int getPayYear() {
        return payYear;
    }

    public void setPayYear(int payYear) {
        this.payYear = payYear;
    }

    public int getPayMonth() {
        return payMonth;
    }

    public void setPayMonth(int payMonth) {
        this.payMonth = payMonth;
    }

    public BigDecimal getBaseSalary() {
        return baseSalary;
    }

    public void setBaseSalary(BigDecimal baseSalary) {
        this.baseSalary = baseSalary;
    }

    public BigDecimal getAllowances() {
        return allowances;
    }

    public void setAllowances(BigDecimal allowances) {
        this.allowances = allowances;
    }

    public BigDecimal getBonus() {
        return bonus;
    }

    public void setBonus(BigDecimal bonus) {
        this.bonus = bonus;
    }

    public BigDecimal getDeductions() {
        return deductions;
    }

    public void setDeductions(BigDecimal deductions) {
        this.deductions = deductions;
    }

    public BigDecimal getNetSalary() {
        return netSalary;
    }

    public void setNetSalary(BigDecimal netSalary) {
        this.netSalary = netSalary;
    }

    public PaymentStatus getPaymentStatus() {
        return paymentStatus;
    }

    public void setPaymentStatus(PaymentStatus paymentStatus) {
        this.paymentStatus = paymentStatus;
    }

    public LocalDate getPaidOn() {
        return paidOn;
    }

    public void setPaidOn(LocalDate paidOn) {
        this.paidOn = paidOn;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    @Override
    public String toString() {
        return "SalaryRecord{id=" + salaryId + ", empId=" + employeeId + ", period=" + payYear + "-" + payMonth + ", net=" + netSalary + "}";
    }
}