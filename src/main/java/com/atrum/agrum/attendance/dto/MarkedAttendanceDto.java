package com.atrum.agrum.attendance.dto;

import java.time.LocalDate;

/**
 * An attendance a worker already has on a date (FSD v2.8 CR-05), so the record screens can show
 * "Already marked: Plucking" and refuse the same work type (AT-02) or a second weighed one (AT-20).
 */
public record MarkedAttendanceDto(
        String employeeCode,
        LocalDate attendanceDate,
        String estateId,
        String workType,
        String workTypeName,
        boolean weighingRequired
) {}
