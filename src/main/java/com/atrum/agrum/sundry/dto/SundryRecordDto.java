package com.atrum.agrum.sundry.dto;

import com.atrum.agrum.attendance.Attendance;
import com.atrum.agrum.attendance.AttendanceCategory;
import com.atrum.agrum.sundry.SundryRecord;
import com.atrum.agrum.weight.DayClassification;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** One row of Sundry Records (FSD v2.8 2.11 B.2). */
public record SundryRecordDto(
        Long sundryId,
        UUID attendanceId,
        // The date worked; the previous day for backdated attendance (CR-07)
        LocalDate attendanceDate,
        // When the attendance was recorded
        Instant recordedAt,
        String employeeCode,
        String employeeName,
        AttendanceCategory attendanceCategory,
        String estateId,
        String estateName,
        String divisionCode,
        String divisionDescription,
        String fieldCode,
        String fieldDescription,
        String workType,
        String workTypeName,
        DayClassification dayType,
        String recordedBy,
        // Latest Day change; null if never changed
        String changedBy,
        Instant changedAt,
        String changeReason,
        // For SR-06: send back with Change Day
        Integer rowVersion
) {
    public static SundryRecordDto from(SundryRecord record) {
        Attendance a = record.getAttendance();
        return new SundryRecordDto(
                record.getId(),
                record.getAttendanceId(),
                a.getAttendanceDate(),
                a.getRecordedAt(),
                a.getEmployee().getEmployeeCode(),
                a.getEmployee().getFullName(),
                a.getAttendanceCategory(),
                a.getEstateId(),
                a.getEstate().getName(),
                a.getDivisionCode(),
                a.getDivision() == null ? null : a.getDivision().getDescription(),
                a.getFieldCode(),
                a.getField() == null ? null : a.getField().getDescription(),
                a.getWorkTypeCode(),
                a.getWorkType() == null ? null : a.getWorkType().getName(),
                record.getDayType(),
                a.getRecordedBy().getUsername(),
                record.getChangedBy() == null ? null : record.getChangedBy().getUsername(),
                record.getChangedAt(),
                record.getChangeReason(),
                record.getRowVersion());
    }
}
