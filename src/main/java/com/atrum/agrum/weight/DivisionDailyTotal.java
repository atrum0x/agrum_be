package com.atrum.agrum.weight;

import com.atrum.agrum.division.Division;
import com.atrum.agrum.estate.Estate;
import jakarta.persistence.*;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.Filter;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/**
 * Division Daily Total (FSD v2.8 section 2.10, CR-02): one row per site, division and day, written by
 * the 10 pm run together with the Daily Weight Summary. The division's variance % is applied to the
 * division's total only. Rows for a date are deleted and inserted again on each run, never edited.
 * Not an EstateSecuredEntity because the site is part of the key; the estate filter is declared here.
 */
@Entity
@Table(
        name = "division_daily_totals",
        indexes = {
                @Index(name = "idx_ddt_date_estate", columnList = "summary_date, estate_id")
        }
)
@IdClass(DivisionDailyTotal.Key.class)
@Getter
@Setter
@NoArgsConstructor
@Filter(name = "estateSecurityFilter", condition = "estate_id IN (:allowedEstates)")
public class DivisionDailyTotal {

    @Id
    @Column(name = "summary_date", nullable = false)
    private LocalDate summaryDate;

    @Id
    @Column(name = "estate_id", nullable = false)
    private String estateId;

    @Id
    @Column(name = "division_code", nullable = false, length = 30)
    private String divisionCode;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "estate_id", insertable = false, updatable = false)
    private Estate estate;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumns({
            @JoinColumn(name = "estate_id", referencedColumnName = "estate_id", insertable = false, updatable = false),
            @JoinColumn(name = "division_code", referencedColumnName = "division_code", insertable = false, updatable = false)
    })
    private Division division;

    // Workers of this division with weighings in use that day
    @Column(name = "worker_count", nullable = false)
    private Integer workerCount;

    // Weighings in use (not cancelled)
    @Column(name = "transaction_count", nullable = false)
    private Integer transactionCount;

    // Sum of Weight Picked of the division's weighings in use
    @Column(name = "total_weight_kg", nullable = false, precision = 10, scale = 2)
    private BigDecimal totalWeightKg;

    // The division's Variance (%) at the time of the run (Proposed)
    @Column(name = "variance_percent", nullable = false, precision = 6, scale = 2)
    private BigDecimal variancePercent;

    // totalWeightKg x variancePercent / 100, 2 dp half up
    @Column(name = "variance_kg", nullable = false, precision = 10, scale = 2)
    private BigDecimal varianceKg;

    @Column(name = "total_after_variance_kg", nullable = false, precision = 10, scale = 2)
    private BigDecimal totalAfterVarianceKg;

    @Column(name = "calculated_at", nullable = false)
    private Instant calculatedAt;

    @Getter
    @Setter
    @NoArgsConstructor
    @EqualsAndHashCode
    public static class Key implements Serializable {
        private LocalDate summaryDate;
        private String estateId;
        private String divisionCode;
    }
}
