package com.atrum.agrum.weight;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Weight arithmetic from FSD sections 3.1–3.4. BigDecimal, 2 dp, HALF_UP throughout.
 */
public final class WeightCalculator {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    private static final int SCALE = 2;

    private WeightCalculator() {}

    // WE-06 / WH-06: greater than 0 with at most 2 decimals
    public static boolean isValidWeight(BigDecimal weightKg) {
        return weightKg != null && weightKg.signum() > 0 && weightKg.stripTrailingZeros().scale() <= SCALE;
    }

    /**
     * Half / Full Day and overweight (3.3, FSD v2.8 CR-06) from the site norms at run time (D-05).
     * total >= Day Calculation full-day norm: Full Day, overweight = total - Overweight full-day norm
     * (not less than 0); otherwise Half Day, overweight = max(0, total - Overweight half-day norm).
     */
    public static DayResult classify(BigDecimal dailyTotalKg, BigDecimal dayFullNormKg,
                                     BigDecimal owFullNormKg, BigDecimal owHalfNormKg) {
        BigDecimal total = dailyTotalKg.setScale(SCALE, RoundingMode.HALF_UP);
        boolean fullDay = total.compareTo(dayFullNormKg.setScale(SCALE, RoundingMode.HALF_UP)) >= 0;
        BigDecimal norm = fullDay ? owFullNormKg : owHalfNormKg;
        BigDecimal over = total.subtract(norm.setScale(SCALE, RoundingMode.HALF_UP));
        return new DayResult(fullDay ? DayClassification.FULL_DAY : DayClassification.HALF_DAY,
                over.signum() > 0 ? over : BigDecimal.ZERO.setScale(SCALE));
    }

    /** Division variance (3.1, CR-02): total x variance / 100, rounded to 2 decimals half up (Proposed). */
    public static BigDecimal varianceKg(BigDecimal totalKg, BigDecimal variancePercent) {
        return totalKg.multiply(variancePercent).divide(HUNDRED, SCALE, RoundingMode.HALF_UP);
    }

    public record DayResult(DayClassification classification, BigDecimal overweightKg) {}
}
