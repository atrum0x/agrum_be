package com.atrum.agrum.mobile.dto;

import java.math.BigDecimal;

public record MobileEstateDto(
        String id,
        String name,
        Integer maxDailyTransactions,
        BigDecimal dayFullNormKg,
        BigDecimal owFullNormKg,
        BigDecimal owHalfNormKg
) {}
