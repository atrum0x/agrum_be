package com.atrum.agrum.employee.dto;

import com.atrum.agrum.attendance.AttendanceCategory;
import com.atrum.agrum.employee.EmploymentStatus;

import java.time.Instant;
import java.time.LocalDate;

public record EmployeeDto(
        String employeeCode,
        String firstName,
        String lastName,
        String nic,
        String phoneNumber,
        String bankAccountNumber,
        String designation,
        AttendanceCategory employeeCategory,
        EmploymentStatus employmentStatus,
        LocalDate startDate,
        LocalDate endDate,
        String defaultEstateId,
        String defaultDivisionCode,
        String defaultFieldCode,
        String homeEstateId,
        boolean hasUserAccount,
        // CR-01: who activated the person and when; null until activated
        String activatedBy,
        Instant activatedAt
) {
}
