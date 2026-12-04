package com.atrum.agrum.weight.dto;

import com.atrum.agrum.weight.DivisionDailyTotal;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public record DivisionDailyTotalDto(
        LocalDate summaryDate,
        String estateId,
        String estateName,
        String divisionCode,
        String divisionDescription,
        // "No. of Pluckers"
        int workerCount,
        int transactionCount,
        BigDecimal totalWeightKg,
        BigDecimal variancePercent,
        BigDecimal varianceKg,
        BigDecimal totalAfterVarianceKg,
        // "Last Updated"
        Instant calculatedAt
) {
    public static DivisionDailyTotalDto from(DivisionDailyTotal total) {
        return new DivisionDailyTotalDto(
                total.getSummaryDate(),
                total.getEstateId(),
                total.getEstate().getName(),
                total.getDivisionCode(),
                total.getDivision() == null ? null : total.getDivision().getDescription(),
                total.getWorkerCount(),
                total.getTransactionCount(),
                total.getTotalWeightKg(),
                total.getVariancePercent(),
                total.getVarianceKg(),
                total.getTotalAfterVarianceKg(),
                total.getCalculatedAt());
    }
}
