package com.atrum.agrum.attendance;

import java.time.LocalDate;
import java.util.UUID;

/** Test data for the attendance repository's projections. */
public final class AttendanceTestData {

    private AttendanceTestData() {}

    public static AttendanceRepository.Marked marked(String employeeCode, LocalDate date, String workType,
                                                     boolean weighingRequired) {
        return marked(UUID.randomUUID(), employeeCode, date, workType, weighingRequired);
    }

    public static AttendanceRepository.Marked marked(UUID attendanceId, String employeeCode, LocalDate date,
                                                     String workType, boolean weighingRequired) {
        return new AttendanceRepository.Marked() {
            public UUID getAttendanceId() { return attendanceId; }
            public String getEmployeeCode() { return employeeCode; }
            public LocalDate getAttendanceDate() { return date; }
            public String getEstateId() { return "S01"; }
            public String getWorkTypeCode() { return workType; }
            public String getWorkTypeName() {
                return workType.charAt(0) + workType.substring(1).toLowerCase();
            }
            public Boolean getWeighingRequired() { return weighingRequired; }
        };
    }
}
