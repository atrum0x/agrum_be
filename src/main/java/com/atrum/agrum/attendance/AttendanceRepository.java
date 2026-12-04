package com.atrum.agrum.attendance;

import com.atrum.agrum.employee.Employee;
import com.atrum.agrum.user.AppUser;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface AttendanceRepository extends JpaRepository<Attendance, UUID> {

    /** An attendance already on a date, with its work type (CR-05). */
    interface Marked {
        UUID getAttendanceId();
        String getEmployeeCode();
        LocalDate getAttendanceDate();
        String getEstateId();
        String getWorkTypeCode();
        String getWorkTypeName();
        Boolean getWeighingRequired();
    }

    String MARKED_SELECT = """
            SELECT a.attendance_id AS "attendanceId", a.employee_code AS "employeeCode",
                   a.attendance_date AS "attendanceDate", a.estate_id AS "estateId",
                   a.work_type_code AS "workTypeCode", wt.name AS "workTypeName",
                   wt.weighing_required AS "weighingRequired"
            FROM attendance a
            JOIN work_types wt ON wt.estate_id = a.estate_id AND wt.work_type_code = a.work_type_code
            """;

    // Native so the estate filter does not apply: AT-02 / AT-20 must see attendance recorded at every site
    @Query(value = MARKED_SELECT + " WHERE a.attendance_date = :date AND a.employee_code IN (:employeeCodes)",
            nativeQuery = true)
    List<Marked> findMarkedOn(@Param("date") LocalDate date, @Param("employeeCodes") List<String> employeeCodes);

    // Native for the same reason: the record screens show workers marked at any site
    @Query(value = MARKED_SELECT + " WHERE a.attendance_date IN (:dates) ORDER BY a.employee_code, wt.name",
            nativeQuery = true)
    List<Marked> findAllMarkedOn(@Param("dates") List<LocalDate> dates);

    // JPQL, so the estate filter limits this to the user's visible sites
    @Query("SELECT a FROM Attendance a WHERE a.attendanceId = :attendanceId")
    Optional<Attendance> findVisibleById(@Param("attendanceId") UUID attendanceId);

    // Locked while a weighing is saved, so two phones can't both take the last slot (WE-04)
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM Attendance a WHERE a.attendanceId = :attendanceId")
    Optional<Attendance> findVisibleByIdForUpdate(@Param("attendanceId") UUID attendanceId);

    // Weighing worker picker: attendance on the date, weighing-required work type, active site (WE-02, WE-03, WE-05)
    @Query("""
            SELECT a FROM Attendance a
            JOIN FETCH a.employee e
            JOIN FETCH a.estate est
            JOIN FETCH a.workType wt
            JOIN FETCH a.division
            JOIN FETCH a.field
            WHERE a.attendanceDate = :date
              AND wt.weighingRequired = TRUE
              AND est.active = TRUE
              AND (
                  :employee = ''
                  OR LOWER(e.employeeCode) LIKE LOWER(CONCAT('%', :employee, '%'))
                  OR LOWER(e.firstName) LIKE LOWER(CONCAT('%', :employee, '%'))
                  OR LOWER(e.lastName) LIKE LOWER(CONCAT('%', :employee, '%'))
              )
            ORDER BY e.employeeCode
            """)
    List<Attendance> findWeighable(@Param("date") LocalDate date, @Param("employee") String employee);

    @Query("""
            SELECT a FROM Attendance a
            JOIN FETCH a.employee e
            JOIN FETCH a.estate
            JOIN FETCH a.workType
            JOIN FETCH a.division
            JOIN FETCH a.field
            JOIN FETCH a.recordedBy u
            WHERE a.attendanceDate BETWEEN :dateFrom AND :dateTo
              AND (:estateId = '' OR a.estateId = :estateId)
              AND (:divisionCode = '' OR a.divisionCode = :divisionCode)
              AND (:fieldCode = '' OR a.fieldCode = :fieldCode)
              AND (:workType = '' OR a.workTypeCode = :workType)
              AND (:recordedBy = '' OR u.username = :recordedBy)
              AND (
                  :employee = ''
                  OR LOWER(e.employeeCode) LIKE LOWER(CONCAT('%', :employee, '%'))
                  OR LOWER(e.firstName) LIKE LOWER(CONCAT('%', :employee, '%'))
                  OR LOWER(e.lastName) LIKE LOWER(CONCAT('%', :employee, '%'))
              )
            ORDER BY a.attendanceDate, a.estateId, e.employeeCode
            """)
    List<Attendance> search(@Param("dateFrom") LocalDate dateFrom,
                            @Param("dateTo") LocalDate dateTo,
                            @Param("employee") String employee,
                            @Param("estateId") String estateId,
                            @Param("divisionCode") String divisionCode,
                            @Param("fieldCode") String fieldCode,
                            @Param("workType") String workType,
                            @Param("recordedBy") String recordedBy);

    // JPQL, so the estate filter limits it to the user's sites (Dashboard, FSD 2.2). A worker can have
    // several attendances a day (CR-05) but is present once
    @Query("SELECT COUNT(DISTINCT a.employee.employeeCode) FROM Attendance a WHERE a.attendanceDate = :date")
    long countWorkersOn(@Param("date") LocalDate date);

    /** Filter suggestions: workers who appear in rows the user can see (JPQL, so the estate filter applies). */
    @Query("""
            SELECT DISTINCT e FROM Attendance a JOIN a.employee e
            WHERE :search = ''
               OR LOWER(e.employeeCode) LIKE LOWER(CONCAT('%', :search, '%'))
               OR LOWER(e.firstName) LIKE LOWER(CONCAT('%', :search, '%'))
               OR LOWER(e.lastName) LIKE LOWER(CONCAT('%', :search, '%'))
            ORDER BY e.employeeCode
            """)
    List<Employee> findWorkerOptions(@Param("search") String search,
                                     Pageable pageable);

    /** Filter suggestions: users who appear in rows the user can see (JPQL, so the estate filter applies). */
    @Query("SELECT DISTINCT u FROM Attendance a JOIN a.recordedBy u ORDER BY u.username")
    List<AppUser> findRecorderOptions();
}
