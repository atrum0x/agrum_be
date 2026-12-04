package com.atrum.agrum.attendance;

import com.atrum.agrum.common.dto.FilterOptionDto;
import org.springframework.data.domain.PageRequest;

import com.atrum.agrum.attendance.AttendanceSiteValidator.AttendanceSite;
import com.atrum.agrum.attendance.dto.AttendanceDefaultsDto;
import com.atrum.agrum.attendance.dto.AttendanceDto;
import com.atrum.agrum.attendance.dto.AttendanceSearchRequest;
import com.atrum.agrum.attendance.dto.AttendanceWorkerDto;
import com.atrum.agrum.attendance.dto.AttendanceWorkerRequest;
import com.atrum.agrum.attendance.dto.MarkedAttendanceDto;
import com.atrum.agrum.attendance.dto.RecordAttendanceRequest;
import com.atrum.agrum.attendance.dto.SyncAttendanceRecord;
import com.atrum.agrum.attendance.dto.SyncAttendanceResult;
import com.atrum.agrum.employee.Employee;
import com.atrum.agrum.employee.EmployeeRepository;
import com.atrum.agrum.employee.EmploymentStatus;
import com.atrum.agrum.estate.Estate;
import com.atrum.agrum.sundry.SundryRecordService;
import com.atrum.agrum.workType.WorkType;
import com.atrum.agrum.user.AppUser;
import com.atrum.agrum.user.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.atrum.agrum.exception.InsufficientPermissionException;
import com.atrum.agrum.security.PermissionChecker;
import org.springframework.util.StringUtils;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AttendanceService {

    // A phone clock slightly ahead of the server is not a future record
    private static final Duration MAX_CLOCK_SKEW = Duration.ofMinutes(5);
    // Keeps the last-correction IN list well under Postgres' bind parameter limit
    private static final int LOOKUP_CHUNK_SIZE = 1000;

    private final AttendanceRepository attendanceRepository;
    private final AttendanceCorrectionRepository attendanceCorrectionRepository;
    private final EmployeeRepository employeeRepository;
    private final AttendanceSiteValidator siteValidator;
    private final UserService userService;
    private final PermissionChecker permissionChecker;
    private final SundryRecordService sundryRecordService;
    private final Clock clock;

    @Transactional(readOnly = true)
    public AttendanceDefaultsDto getDefaults() {
        AppUser user = userService.getCurrentUser();
        Employee employee = user.getEmployee();
        return new AttendanceDefaultsDto(
                LocalDate.now(clock),
                clock.instant(),
                employee == null ? null : idOf(employee.getDefaultEstate()));
    }

    /**
     * Workers for the picker: Active, employed on the date, from all sites. Workers already marked that day
     * are listed too, with the work types they have (CR-05), so the screen can show "Already marked: Plucking".
     */
    @Transactional(readOnly = true)
    public List<AttendanceWorkerDto> getAvailableWorkers(String search, LocalDate date) {
        LocalDate today = LocalDate.now(clock);
        LocalDate day = date == null ? today : date;
        // AT-11 / AT-21: only today or the previous day can be recorded
        if (day.isAfter(today) || day.isBefore(today.minusDays(1))) {
            throw new IllegalArgumentException(AttendanceMessages.AT_21_BACKDATE);
        }
        // Postgres cannot type a null parameter in ":search IS NULL", so pass "" for no search
        String term = StringUtils.hasText(search) ? search.trim() : "";
        Map<String, List<MarkedAttendanceDto>> marked = attendanceRepository.findAllMarkedOn(List.of(day)).stream()
                .map(AttendanceService::toMarked)
                .collect(Collectors.groupingBy(MarkedAttendanceDto::employeeCode));
        return employeeRepository.findEmployedOn(EmploymentStatus.ACTIVE, day, term).stream()
                .map(employee -> new AttendanceWorkerDto(
                        employee.getEmployeeCode(),
                        employee.getFullName(),
                        idOf(employee.getDefaultEstate()),
                        idOf(employee.getHomeEstate()),
                        employee.getDefaultDivisionCode(),
                        employee.getDefaultFieldCode(),
                        employee.getEmployeeCategory(),
                        marked.getOrDefault(employee.getEmployeeCode(), List.of())))
                .toList();
    }

    public static MarkedAttendanceDto toMarked(AttendanceRepository.Marked marked) {
        return new MarkedAttendanceDto(marked.getEmployeeCode(), marked.getAttendanceDate(), marked.getEstateId(),
                marked.getWorkTypeCode(), marked.getWorkTypeName(), Boolean.TRUE.equals(marked.getWeighingRequired()));
    }

    /** Web batch: all workers are saved, or none. */
    @Transactional
    public List<AttendanceDto> recordAttendance(RecordAttendanceRequest request) {
        AppUser user = userService.getCurrentUser();
        // AT-01
        if (request.workers() == null || request.workers().isEmpty()) {
            throw new IllegalArgumentException(AttendanceMessages.AT_01_NO_WORKERS);
        }
        Instant now = clock.instant();
        AttendanceSite site = siteValidator.resolve(request.estateId(), request.workType(), request.divisionCode(),
                request.fieldCode());
        // AT-11 / AT-21: the server date on web, or the previous day for a backdate work type (CR-07)
        LocalDate date = webDate(request.attendanceDate(), site.workType());

        List<String> employeeCodes = request.workers().stream()
                .map(worker -> worker.employeeCode() == null ? "" : worker.employeeCode().trim())
                .toList();
        Map<String, Employee> employees = employeeRepository.findAllById(employeeCodes).stream()
                .collect(Collectors.toMap(Employee::getEmployeeCode, Function.identity()));
        checkNotRecorded(date, employeeCodes, employees, site.workType());

        List<Attendance> rows = new ArrayList<>();
        for (int i = 0; i < request.workers().size(); i++) {
            AttendanceWorkerRequest worker = request.workers().get(i);
            Employee employee = employees.get(employeeCodes.get(i));
            if (employee == null) {
                throw new IllegalArgumentException("Worker not found: " + employeeCodes.get(i));
            }
            rows.add(newAttendance(user, site, employee, worker.attendanceCategory(),
                    UUID.randomUUID(), date, now));
        }
        List<Attendance> saved = save(rows);
        // CR-04: work that is not weighed gets a Sundry Record, Full Day
        sundryRecordService.createFor(saved);
        return saved.stream()
                .map(attendance -> AttendanceDto.from(attendance, null))
                .toList();
    }

    /**
     * One phone record in its own transaction. Called by AttendanceSyncService,
     * which turns a thrown validation error into a Rejected result.
     */
    @Transactional
    public SyncAttendanceResult recordSynced(SyncAttendanceRecord record) {
        if (record.attendanceId() == null) {
            throw new IllegalArgumentException("Attendance ID is required");
        }
        // AT-12: already received, e.g. the reply to an earlier send was lost
        if (attendanceRepository.existsById(record.attendanceId())) {
            return SyncAttendanceResult.sent(record.attendanceId());
        }
        AppUser user = userService.getCurrentUser();
        AttendanceSite site = siteValidator.resolve(record.estateId(), record.workType(), record.divisionCode(),
                record.fieldCode());
        checkRecordedOnItsDate(record, site.workType());

        String employeeCode = record.employeeCode() == null ? "" : record.employeeCode().trim();
        Employee employee = employeeRepository.findById(employeeCode)
                .orElseThrow(() -> new IllegalArgumentException("Worker not found: " + employeeCode));
        checkNotRecorded(record.attendanceDate(), List.of(employeeCode), Map.of(employeeCode, employee),
                site.workType());

        List<Attendance> saved = save(List.of(newAttendance(user, site, employee, record.attendanceCategory(),
                record.attendanceId(), record.attendanceDate(), record.recordedAt())));
        sundryRecordService.createFor(saved);
        return SyncAttendanceResult.sent(record.attendanceId());
    }

    /** List / search, limited to the user's visible sites by the estate filter. */
    @Transactional(readOnly = true)
    public List<AttendanceDto> searchAttendance(AttendanceSearchRequest request) {
        LocalDate today = LocalDate.now(clock);
        LocalDate dateFrom = request.dateFrom() != null ? request.dateFrom() : today;
        LocalDate dateTo = request.dateTo() != null ? request.dateTo() : today;
        if (dateFrom.isAfter(dateTo)) {
            throw new IllegalArgumentException("Date From must be on or before Date To.");
        }

        List<Attendance> rows = attendanceRepository.search(dateFrom, dateTo,
                term(request.employee()), term(request.estateId()), term(request.divisionCode()),
                term(request.fieldCode()),
                term(request.workType()), term(request.recordedBy()));
        Map<UUID, AttendanceCorrection> lastCorrections = findLastCorrections(
                rows.stream().map(Attendance::getAttendanceId).toList());
        return rows.stream()
                .map(attendance -> AttendanceDto.from(attendance, lastCorrections.get(attendance.getAttendanceId())))
                .toList();
    }

    // AT-11 / AT-21 on the web: today, or the previous day for a Backdate Attendance work type (CR-07)
    private LocalDate webDate(LocalDate requested, WorkType workType) {
        LocalDate today = LocalDate.now(clock);
        if (requested == null || requested.equals(today)) {
            return today;
        }
        if (requested.isAfter(today)) {
            throw new IllegalArgumentException(AttendanceMessages.AT_11_TODAY_ONLY);
        }
        if (!workType.isBackdateAttendance() || !requested.equals(today.minusDays(1))) {
            throw new IllegalArgumentException(AttendanceMessages.AT_21_BACKDATE);
        }
        return requested;
    }

    /**
     * AT-11 / AT-21 on the phone: records are accepted later, but only for the date they were recorded on,
     * or the day before that for a Backdate Attendance work type (CR-07). Never for a future date.
     */
    private void checkRecordedOnItsDate(SyncAttendanceRecord record, WorkType workType) {
        LocalDate today = LocalDate.now(clock);
        if (record.attendanceDate() == null
                || record.recordedAt() == null
                || record.attendanceDate().isAfter(today)
                || record.recordedAt().isAfter(clock.instant().plus(MAX_CLOCK_SKEW))) {
            throw new IllegalArgumentException(AttendanceMessages.AT_11_TODAY_ONLY);
        }
        LocalDate recordedOn = LocalDate.ofInstant(record.recordedAt(), clock.getZone());
        if (record.attendanceDate().equals(recordedOn)) {
            return;
        }
        if (record.attendanceDate().isAfter(recordedOn)) {
            throw new IllegalArgumentException(AttendanceMessages.AT_11_TODAY_ONLY);
        }
        if (!workType.isBackdateAttendance() || !record.attendanceDate().equals(recordedOn.minusDays(1))) {
            throw new IllegalArgumentException(AttendanceMessages.AT_21_BACKDATE);
        }
    }

    /**
     * AT-02: one attendance per worker per work type per day, including the same worker ticked twice in one
     * batch. AT-20: at most one with a weighed work type (CR-05). Checked against every site.
     */
    private void checkNotRecorded(LocalDate date, List<String> employeeCodes, Map<String, Employee> employees,
                                  WorkType workType) {
        Set<String> seen = new HashSet<>();
        for (String employeeCode : employeeCodes) {
            if (!seen.add(employeeCode)) {
                throw new IllegalArgumentException(AttendanceMessages.alreadyRecorded(
                        workerLabel(employeeCode, employees.get(employeeCode)), workType.getName()));
            }
        }
        for (AttendanceRepository.Marked marked : attendanceRepository.findMarkedOn(date, employeeCodes)) {
            String worker = workerLabel(marked.getEmployeeCode(), employees.get(marked.getEmployeeCode()));
            if (marked.getWorkTypeCode().equals(workType.getWorkTypeCode())) {
                throw new IllegalArgumentException(AttendanceMessages.alreadyRecorded(worker, marked.getWorkTypeName()));
            }
            if (workType.isWeighingRequired() && Boolean.TRUE.equals(marked.getWeighingRequired())) {
                throw new IllegalArgumentException(AttendanceMessages.secondWeighed(worker));
            }
        }
    }

    private Attendance newAttendance(AppUser user, AttendanceSite site, Employee employee,
                                     AttendanceCategory category, UUID attendanceId,
                                     LocalDate date, Instant recordedAt) {
        String worker = workerLabel(employee.getEmployeeCode(), employee);
        // AT-03
        if (employee.getEmploymentStatus() != EmploymentStatus.ACTIVE) {
            throw new IllegalArgumentException(worker + ": " + AttendanceMessages.AT_03_INACTIVE_WORKER);
        }
        // AT-04
        if ((employee.getStartDate() != null && employee.getStartDate().isAfter(date))
                || (employee.getEndDate() != null && employee.getEndDate().isBefore(date))) {
            throw new IllegalArgumentException(worker + ": " + AttendanceMessages.AT_04_NOT_EMPLOYED);
        }
        // AT-08
        if (category == null) {
            throw new IllegalArgumentException(worker + ": " + AttendanceMessages.AT_08_CATEGORY);
        }
        String estateId = site.estate().getId();
        // AT-06 (CL-03): a worker away from their default site needs the other-site endpoint granted,
        // also for phone sync. Workers without a default site are not restricted
        Estate defaultEstate = employee.getDefaultEstate();
        if (defaultEstate != null && !defaultEstate.getId().equals(estateId)
                && !permissionChecker.isCurrentUserGranted("POST", AttendanceController.OTHER_SITE_PATH)) {
            throw new InsufficientPermissionException(AttendanceMessages.otherSite(worker));
        }

        Attendance attendance = new Attendance();
        attendance.setAttendanceId(attendanceId);
        attendance.setAttendanceDate(date);
        attendance.setEmployee(employee);
        attendance.setEstateId(estateId);
        // Read-only mapping; set so the returned DTO has the estate without a reload
        attendance.setEstate(site.estate());
        attendance.setHomeEstate(employee.getHomeEstate());
        attendance.setWorkType(site.workType());
        attendance.setDivision(site.division());
        attendance.setField(site.field());
        attendance.setAttendanceCategory(category);
        attendance.setRecordedBy(user);
        attendance.setRecordedAt(recordedAt);
        return attendance;
    }

    private List<Attendance> save(List<Attendance> rows) {
        try {
            // The ids are assigned, but the null version makes save() insert rather than merge
            return attendanceRepository.saveAllAndFlush(rows);
        } catch (DataIntegrityViolationException e) {
            // Another phone or user recorded one of these workers for this work type after the AT-02 check
            Attendance first = rows.getFirst();
            String worker = rows.size() == 1
                    ? workerLabel(first.getEmployee().getEmployeeCode(), first.getEmployee())
                    : "One of the selected workers";
            throw new IllegalArgumentException(
                    AttendanceMessages.alreadyRecorded(worker, first.getWorkType().getName()), e);
        }
    }

    private Map<UUID, AttendanceCorrection> findLastCorrections(List<UUID> attendanceIds) {
        Map<UUID, AttendanceCorrection> lastCorrections = new HashMap<>();
        for (int from = 0; from < attendanceIds.size(); from += LOOKUP_CHUNK_SIZE) {
            List<UUID> chunk = attendanceIds.subList(from, Math.min(from + LOOKUP_CHUNK_SIZE, attendanceIds.size()));
            for (AttendanceCorrection correction : attendanceCorrectionRepository.findLatestFor(chunk)) {
                lastCorrections.putIfAbsent(correction.getAttendanceId(), correction);
            }
        }
        return lastCorrections;
    }

    private static String workerLabel(String employeeCode, Employee employee) {
        return employee == null ? employeeCode : employee.getFullName() + " (" + employeeCode + ")";
    }

    private static String idOf(Estate estate) {
        return estate == null ? null : estate.getId();
    }

    private static String term(String value) {
        return StringUtils.hasText(value) ? value.trim() : "";
    }

    /** Worker filter suggestions: workers with attendance at the user's sites. */
    @Transactional(readOnly = true)
    public List<FilterOptionDto> getWorkerOptions(String search) {
        return attendanceRepository.findWorkerOptions(FilterOptionDto.searchTerm(search),
                        PageRequest.of(0, FilterOptionDto.WORKER_LIMIT))
                .stream().map(FilterOptionDto::of).toList();
    }

    /** Recorder filter suggestions: users who recorded attendance at the user's sites. */
    @Transactional(readOnly = true)
    public List<FilterOptionDto> getRecorderOptions() {
        return attendanceRepository.findRecorderOptions().stream().map(FilterOptionDto::of).toList();
    }
}
