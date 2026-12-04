package com.atrum.agrum.attendance.dto;

import java.time.LocalDate;
import java.util.List;

/**
 * One batch from the web: one site, work type, division and field for all ticked workers.
 * attendanceDate is optional: today, or the previous day for a Backdate Attendance work type (CR-07).
 */
public record RecordAttendanceRequest(
        String estateId,
        String workType,
        String divisionCode,
        String fieldCode,
        List<AttendanceWorkerRequest> workers,
        LocalDate attendanceDate
) {}
