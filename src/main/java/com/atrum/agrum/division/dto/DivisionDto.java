package com.atrum.agrum.division.dto;

import com.atrum.agrum.division.Division;

import java.math.BigDecimal;

public record DivisionDto(
        String divisionCode,
        String estateId,
        String description,
        BigDecimal variancePercent
) {
    public static DivisionDto from(Division division) {
        return new DivisionDto(division.getDivisionCode(), division.getEstateId(), division.getDescription(),
                division.getVariancePercent());
    }
}
