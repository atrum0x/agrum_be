package com.atrum.agrum.mobile.dto;

import com.atrum.agrum.attendance.dto.AttendanceWorkerDto;
import com.atrum.agrum.attendance.dto.MarkedAttendanceDto;
import com.atrum.agrum.weight.dto.WeighableWorkerDto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * Everything the phone keeps for working offline (FSD 5.4), in one call. The phone refreshes it at
 * login and after each successful send.
 */
public record MobileSetupDto(
        LocalDate today,
        // The phone keeps its offset from this to check "today only" offline (D-10, AT-11)
        Instant serverTime,
        // The logged-in supervisor's default site; null if they have none
        String defaultEstateId,
        // Active sites the user can see
        List<MobileEstateDto> estates,
        List<MobileWorkTypeDto> workTypes,
        List<MobileDivisionDto> divisions,
        // Each field names its division
        List<MobileFieldDto> fields,
        // Active workers employed today, from all sites (attendance can be for other-site workers)
        List<AttendanceWorkerDto> workers,
        // Attendance today and yesterday on any site, with the work type, so the phone can show
        // "Already marked" and refuse the same work type (AT-02) or a second weighed one (AT-20) (CR-05)
        List<MarkedAttendanceDto> markedAttendance,
        // Today's attendance at the user's sites with a weighing-required work type, with entries so
        // far and the last entry number, so the weighing screen works offline (FSD 2.7, 5.4)
        List<WeighableWorkerDto> weighableToday
) {}
