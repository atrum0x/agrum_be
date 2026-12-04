package com.atrum.agrum.sundry.dto;

import com.atrum.agrum.weight.DayClassification;

/** Change Day (FSD v2.8 2.11 B.3). */
public record ChangeSundryDayRequest(
        DayClassification dayType,
        // SR-04: mandatory, up to 300 characters
        String changeReason,
        // The version the user opened (SR-06)
        Integer rowVersion
) {}
