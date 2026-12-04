package com.atrum.agrum.sundry.dto;

import com.atrum.agrum.sundry.SundryChangeAction;
import com.atrum.agrum.sundry.SundryRecordChange;
import com.atrum.agrum.weight.DayClassification;

import java.time.Instant;

public record SundryRecordChangeDto(
        Long changeId,
        SundryChangeAction action,
        DayClassification oldDayType,
        DayClassification newDayType,
        String changeReason,
        String details,
        String changedBy,
        Instant changedAt
) {
    public static SundryRecordChangeDto from(SundryRecordChange change) {
        return new SundryRecordChangeDto(
                change.getId(),
                change.getAction(),
                change.getOldDayType(),
                change.getNewDayType(),
                change.getChangeReason(),
                change.getDetails(),
                change.getChangedBy().getUsername(),
                change.getChangedAt());
    }
}
