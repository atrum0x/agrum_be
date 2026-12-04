package com.atrum.agrum.attendance.dto;

import com.atrum.agrum.attendance.AttendanceCategory;

import java.util.List;

/**
 * A worker that can be ticked on the record screen, with the defaults the screen pre-fills.
 */
public record AttendanceWorkerDto(
        String employeeCode,
        String fullName,
        String defaultEstateId,
        String homeEstateId,
        String defaultDivisionCode,
        String defaultFieldCode,
        // Null when the employee's category text is not one of the attendance categories
        AttendanceCategory defaultCategory,
        // Attendance the worker already has on the requested date (CR-05); empty in the phone setup,
        // which sends MobileSetupDto.markedAttendance instead
        List<MarkedAttendanceDto> marked
) {}
