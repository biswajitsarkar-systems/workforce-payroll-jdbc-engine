package io.github.biswajitsarkarsystems.workforce.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

public class AttendanceRecord {

    public enum AttendanceStatus {
        PRESENT, ABSENT, HALF_DAY, LEAVE, REMOTE
    }

    private Long attendanceId;
    private Long employeeId;
    private LocalDate workDate;
    private AttendanceStatus status;
    private LocalTime checkInTime;
    private LocalTime checkOutTime;
    private BigDecimal hoursWorked;
    private String remarks;
    private LocalDateTime createdAt;

    public AttendanceRecord() {
        this.hoursWorked = BigDecimal.ZERO;
    }

    public AttendanceRecord(
            Long employeeId,
            LocalDate workDate,
            AttendanceStatus status,
            LocalTime checkInTime,
            LocalTime checkOutTime,
            BigDecimal hoursWorked,
            String remarks
    ) {
        this.employeeId = employeeId;
        this.workDate = workDate;
        this.status = status;
        this.checkInTime = checkInTime;
        this.checkOutTime = checkOutTime;
        this.hoursWorked = hoursWorked != null ? hoursWorked : BigDecimal.ZERO;
        this.remarks = remarks;
    }

    public Long getAttendanceId() {
        return attendanceId;
    }

    public void setAttendanceId(Long attendanceId) {
        this.attendanceId = attendanceId;
    }

    public Long getEmployeeId() {
        return employeeId;
    }

    public void setEmployeeId(Long employeeId) {
        this.employeeId = employeeId;
    }

    public LocalDate getWorkDate() {
        return workDate;
    }

    public void setWorkDate(LocalDate workDate) {
        this.workDate = workDate;
    }

    public AttendanceStatus getStatus() {
        return status;
    }

    public void setStatus(AttendanceStatus status) {
        this.status = status;
    }

    public LocalTime getCheckInTime() {
        return checkInTime;
    }

    public void setCheckInTime(LocalTime checkInTime) {
        this.checkInTime = checkInTime;
    }

    public LocalTime getCheckOutTime() {
        return checkOutTime;
    }

    public void setCheckOutTime(LocalTime checkOutTime) {
        this.checkOutTime = checkOutTime;
    }

    public BigDecimal getHoursWorked() {
        return hoursWorked;
    }

    public void setHoursWorked(BigDecimal hoursWorked) {
        this.hoursWorked = hoursWorked;
    }

    public String getRemarks() {
        return remarks;
    }

    public void setRemarks(String remarks) {
        this.remarks = remarks;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    @Override
    public String toString() {
        return "AttendanceRecord{id=" + attendanceId + ", empId=" + employeeId + ", date=" + workDate + ", status=" + status + "}";
    }
}