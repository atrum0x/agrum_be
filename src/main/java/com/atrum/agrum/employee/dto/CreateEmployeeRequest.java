package com.atrum.agrum.employee.dto;

import com.atrum.agrum.attendance.AttendanceCategory;

import java.time.LocalDate;

public record CreateEmployeeRequest(
        String employeeCode,
        String firstName,
        String lastName,
        String nic,
        String phoneNumber,
        String bankAccountNumber,
        String designation,
        AttendanceCategory employeeCategory,
        LocalDate startDate,
        LocalDate endDate,
        String defaultEstateId,
        String defaultDivisionCode,
        String defaultFieldCode,
        String homeEstateId,
        boolean isUserAccount,
        String password
) {
}
