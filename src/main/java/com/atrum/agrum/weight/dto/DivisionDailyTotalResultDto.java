package com.atrum.agrum.weight.dto;

import java.time.Instant;
import java.util.List;

public record DivisionDailyTotalResultDto(
        // Start of the last successful 10 pm run; null before the first run
        Instant lastCalculatedAt,
        List<DivisionDailyTotalDto> rows
) {}
