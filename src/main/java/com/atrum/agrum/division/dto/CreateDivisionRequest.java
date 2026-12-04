package com.atrum.agrum.division.dto;

import java.math.BigDecimal;

public record CreateDivisionRequest(
        String divisionCode,
        String description,
        BigDecimal variancePercent
) {}
