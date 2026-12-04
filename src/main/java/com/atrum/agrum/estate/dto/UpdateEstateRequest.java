package com.atrum.agrum.estate.dto;

import java.math.BigDecimal;

public record UpdateEstateRequest(
        String name,
        String address,
        Boolean active,
        BigDecimal dayFullNormKg,
        BigDecimal owFullNormKg,
        BigDecimal owHalfNormKg,
        Integer maxDailyTransactions
) {}
