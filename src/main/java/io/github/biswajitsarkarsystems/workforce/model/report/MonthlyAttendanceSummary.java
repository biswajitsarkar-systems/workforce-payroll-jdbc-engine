package io.github.biswajitsarkarsystems.workforce.model.report;

public record MonthlyAttendanceSummary(
        long employeeId,
        int loggedDays,
        int fullPresentDays,
        int halfDays,
        int absentDays,
        int leaveDays
) {
}