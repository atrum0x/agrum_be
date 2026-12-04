package com.atrum.agrum.weight;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class WeightCalculatorTest {

    // Site S01 norms (FSD v2.8 section 11, CR-06)
    private static final BigDecimal DAY_FULL = new BigDecimal("24.00");
    private static final BigDecimal OW_FULL = new BigDecimal("17.00");
    private static final BigDecimal OW_HALF = new BigDecimal("9.00");

    private static WeightCalculator.DayResult classify(String total) {
        return WeightCalculator.classify(new BigDecimal(total), DAY_FULL, OW_FULL, OW_HALF);
    }

    @Test
    void TC56_isValidWeight_needsMoreThanZeroAndAtMostTwoDecimals() {
        assertThat(WeightCalculator.isValidWeight(new BigDecimal("12.50"))).isTrue();
        assertThat(WeightCalculator.isValidWeight(new BigDecimal("12.500"))).isTrue();
        assertThat(WeightCalculator.isValidWeight(new BigDecimal("12.505"))).isFalse();
        assertThat(WeightCalculator.isValidWeight(BigDecimal.ZERO)).isFalse();
        assertThat(WeightCalculator.isValidWeight(new BigDecimal("-1.00"))).isFalse();
        assertThat(WeightCalculator.isValidWeight(null)).isFalse();
    }

    @Test
    void TC71_total25_isFullDayWith8Overweight() {
        WeightCalculator.DayResult result = classify("25.00");
        assertThat(result.classification()).isEqualTo(DayClassification.FULL_DAY);
        assertThat(result.overweightKg()).isEqualTo("8.00");
    }

    @Test
    void TC72_total17_isHalfDayWith8Overweight() {
        WeightCalculator.DayResult result = classify("17.00");
        assertThat(result.classification()).isEqualTo(DayClassification.HALF_DAY);
        assertThat(result.overweightKg()).isEqualTo("8.00");
    }

    @Test
    void TC73_total7_isHalfDayWithNoOverweight() {
        WeightCalculator.DayResult result = classify("7.00");
        assertThat(result.classification()).isEqualTo(DayClassification.HALF_DAY);
        assertThat(result.overweightKg()).isEqualTo("0.00");
    }

    @Test
    void TC112_exactlyTheDayNorm_isFullDayOverTheOverweightNorm() {
        WeightCalculator.DayResult result = classify("24.00");
        assertThat(result.classification()).isEqualTo(DayClassification.FULL_DAY);
        assertThat(result.overweightKg()).isEqualTo("7.00");
    }

    @Test
    void TC113_justBelowTheDayNorm_isHalfDayOverTheHalfDayNorm() {
        WeightCalculator.DayResult result = classify("23.99");
        assertThat(result.classification()).isEqualTo(DayClassification.HALF_DAY);
        assertThat(result.overweightKg()).isEqualTo("14.99");
    }

    @Test
    void classify_approvedCorrectionAndCancellationExamples() {
        // E001 correction 13 -> 14 approved: 12 + 14 (section 3.3)
        WeightCalculator.DayResult corrected = classify("26.00");
        assertThat(corrected.classification()).isEqualTo(DayClassification.FULL_DAY);
        assertThat(corrected.overweightKg()).isEqualTo("9.00");
        // E001 weighing 2 cancelled instead: 12 only
        WeightCalculator.DayResult cancelled = classify("12.00");
        assertThat(cancelled.classification()).isEqualTo(DayClassification.HALF_DAY);
        assertThat(cancelled.overweightKg()).isEqualTo("3.00");
    }

    @Test
    void classify_fullDayOverweightIsNeverBelowZero() {
        // An overweight full-day norm above the day norm would make it negative
        WeightCalculator.DayResult result = WeightCalculator.classify(new BigDecimal("24.00"), DAY_FULL,
                new BigDecimal("30.00"), OW_HALF);
        assertThat(result.classification()).isEqualTo(DayClassification.FULL_DAY);
        assertThat(result.overweightKg()).isEqualTo("0.00");
    }

    @Test
    void TC110_divisionVariance_examplesFromSection3_1() {
        assertThat(WeightCalculator.varianceKg(new BigDecimal("250.00"), new BigDecimal("2.00"))).isEqualTo("5.00");
        assertThat(WeightCalculator.varianceKg(new BigDecimal("250.00"), new BigDecimal("-2.00"))).isEqualTo("-5.00");
        assertThat(WeightCalculator.varianceKg(new BigDecimal("180.40"), new BigDecimal("0.00"))).isEqualTo("0.00");
    }

    @Test
    void divisionVariance_roundsHalfUp() {
        // 12.25 x 2 / 100 = 0.245
        assertThat(WeightCalculator.varianceKg(new BigDecimal("12.25"), new BigDecimal("2.00"))).isEqualTo("0.25");
    }
}
