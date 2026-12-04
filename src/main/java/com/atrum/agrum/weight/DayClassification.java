package com.atrum.agrum.weight;

// Daily Weight Summary: total >= Full-Day Norm - Day Calculation -> FULL_DAY, otherwise HALF_DAY (3.3).
// Sundry Records: FULL_DAY when created; a user can change it (2.11). Never used for pay
public enum DayClassification {
    HALF_DAY,
    FULL_DAY
}
