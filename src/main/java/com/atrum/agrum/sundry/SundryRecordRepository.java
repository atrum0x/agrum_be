package com.atrum.agrum.sundry;

import com.atrum.agrum.employee.Employee;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface SundryRecordRepository extends JpaRepository<SundryRecord, Long> {

    // Estate-filtered like any query; Correct / Delete reach it through an attendance at the same site
    Optional<SundryRecord> findByAttendanceId(UUID attendanceId);

    // JPQL, so the estate filter limits this to the user's visible sites (SR-02)
    @Query("SELECT s FROM SundryRecord s WHERE s.id = :id")
    Optional<SundryRecord> findVisibleById(@Param("id") Long id);

    // JPQL, so the estate filter applies (SR-02). Sorted by Attendance Date, Site and Worker EMP No (2.11 C)
    @Query("""
            SELECT s FROM SundryRecord s
            JOIN FETCH s.attendance a
            JOIN FETCH a.employee e
            JOIN FETCH a.estate
            JOIN FETCH a.workType
            JOIN FETCH a.division
            JOIN FETCH a.field
            JOIN FETCH a.recordedBy
            LEFT JOIN FETCH s.changedBy
            WHERE a.attendanceDate BETWEEN :dateFrom AND :dateTo
              AND (:employeeCode = '' OR e.employeeCode = :employeeCode)
              AND (:estateId = '' OR a.estateId = :estateId)
              AND (:divisionCode = '' OR a.divisionCode = :divisionCode)
              AND (:workType = '' OR a.workTypeCode = :workType)
            ORDER BY a.attendanceDate, a.estateId, e.employeeCode
            """)
    List<SundryRecord> search(@Param("dateFrom") LocalDate dateFrom,
                              @Param("dateTo") LocalDate dateTo,
                              @Param("employeeCode") String employeeCode,
                              @Param("estateId") String estateId,
                              @Param("divisionCode") String divisionCode,
                              @Param("workType") String workType);

    /** Filter suggestions: workers with sundry records the user can see (JPQL, so the estate filter applies). */
    @Query("""
            SELECT DISTINCT e FROM SundryRecord s JOIN s.attendance a JOIN a.employee e
            WHERE :search = ''
               OR LOWER(e.employeeCode) LIKE LOWER(CONCAT('%', :search, '%'))
               OR LOWER(e.firstName) LIKE LOWER(CONCAT('%', :search, '%'))
               OR LOWER(e.lastName) LIKE LOWER(CONCAT('%', :search, '%'))
            ORDER BY e.employeeCode
            """)
    List<Employee> findWorkerOptions(@Param("search") String search, Pageable pageable);
}
