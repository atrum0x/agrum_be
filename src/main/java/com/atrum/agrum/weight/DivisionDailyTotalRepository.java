package com.atrum.agrum.weight;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Repository
public interface DivisionDailyTotalRepository extends JpaRepository<DivisionDailyTotal, DivisionDailyTotal.Key> {

    interface DivisionTotal {
        String getEstateId();
        String getDivisionCode();
        BigDecimal getVariancePercent();
        Long getWorkerCount();
        Long getTransactionCount();
        BigDecimal getTotalWeightKg();
    }

    /**
     * Each division's weighings in use (not cancelled, weighing-required work types) for a date, with the
     * division's current variance (2.10, 3.2). Every division of an active site gets a row, with zeros when
     * nothing was weighed; a site made inactive keeps rows only for divisions that have weighings.
     * Native: the 10 pm run has no logged-in user and must see every site.
     */
    @Query(value = """
            WITH weighed AS (
                SELECT w.estate_id, w.division_code,
                       COUNT(DISTINCT w.employee_code) AS worker_count,
                       COUNT(*)                        AS transaction_count,
                       SUM(w.weight_kg)                AS total_weight_kg
                FROM weight_records w
                JOIN work_types wt ON wt.estate_id = w.estate_id AND wt.work_type_code = w.work_type_code
                WHERE w.weigh_date = :date
                  AND w.line_state = 'RECORDED'
                  AND wt.weighing_required = TRUE
                GROUP BY w.estate_id, w.division_code
            )
            SELECT d.estate_id                          AS "estateId",
                   d.division_code                      AS "divisionCode",
                   d.variance_percent                   AS "variancePercent",
                   COALESCE(t.worker_count, 0)          AS "workerCount",
                   COALESCE(t.transaction_count, 0)     AS "transactionCount",
                   COALESCE(t.total_weight_kg, 0)       AS "totalWeightKg"
            FROM divisions d
            JOIN estates e ON e.id = d.estate_id
            LEFT JOIN weighed t ON t.estate_id = d.estate_id AND t.division_code = d.division_code
            WHERE e.active = TRUE OR t.transaction_count IS NOT NULL
            """, nativeQuery = true)
    List<DivisionTotal> calculateTotals(@Param("date") LocalDate date);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = "DELETE FROM division_daily_totals WHERE summary_date = :date", nativeQuery = true)
    int deleteForDate(@Param("date") LocalDate date);

    // JPQL, so the estate filter limits this to the user's visible sites (DD-02)
    @Query("""
            SELECT t FROM DivisionDailyTotal t
            JOIN FETCH t.estate
            LEFT JOIN FETCH t.division
            WHERE t.summaryDate BETWEEN :dateFrom AND :dateTo
              AND (:estateId = '' OR t.estateId = :estateId)
              AND (:divisionCode = '' OR t.divisionCode = :divisionCode)
            ORDER BY t.summaryDate, t.estateId, t.divisionCode
            """)
    List<DivisionDailyTotal> search(@Param("dateFrom") LocalDate dateFrom,
                                    @Param("dateTo") LocalDate dateTo,
                                    @Param("estateId") String estateId,
                                    @Param("divisionCode") String divisionCode);
}
