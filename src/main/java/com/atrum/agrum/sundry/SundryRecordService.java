package com.atrum.agrum.sundry;

import com.atrum.agrum.attendance.Attendance;
import com.atrum.agrum.attendance.dto.AttendanceSnapshot;
import com.atrum.agrum.common.dto.FilterOptionDto;
import com.atrum.agrum.sundry.dto.ChangeSundryDayRequest;
import com.atrum.agrum.sundry.dto.SundryRecordChangeDto;
import com.atrum.agrum.sundry.dto.SundryRecordDto;
import com.atrum.agrum.user.AppUser;
import com.atrum.agrum.user.UserService;
import com.atrum.agrum.weight.DayClassification;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Sundry Records (FSD v2.8 section 2.11, CR-04). Attendance for a work type that is not weighed gets a
 * Sundry Record as Full Day; an authorized user can change the Day with a reason. The attendance services
 * call the hooks below in their own transaction, so the record always follows its attendance.
 */
@Service
@RequiredArgsConstructor
public class SundryRecordService {

    private static final int MAX_REASON_LENGTH = 300;
    private static final int MAX_DETAILS_LENGTH = 500;

    private final SundryRecordRepository sundryRecordRepository;
    private final SundryRecordChangeRepository sundryRecordChangeRepository;
    private final UserService userService;
    private final Clock clock;

    // ---- Hooks for the attendance services ----

    /** A new attendance with a work type that is not weighed creates its Sundry Record, Full Day (2.11 C). */
    public void createFor(List<Attendance> attendances) {
        List<SundryRecord> records = attendances.stream()
                .filter(SundryRecordService::isSundry)
                .map(SundryRecordService::newRecord)
                .toList();
        if (!records.isEmpty()) {
            sundryRecordRepository.saveAll(records);
        }
    }

    /**
     * After Correct Attendance (2.6 C, CR-04): a change between non-weighed work types, or of site, division,
     * field or category, updates the record (it keeps its Day); a change to a weighed work type removes it;
     * a change from a weighed to a non-weighed work type creates one as Full Day.
     */
    public void afterCorrection(Attendance attendance, AttendanceSnapshot oldValues, AttendanceSnapshot newValues,
                                String reason, AppUser user) {
        SundryRecord existing = sundryRecordRepository.findByAttendanceId(attendance.getAttendanceId()).orElse(null);
        if (existing == null) {
            createFor(List.of(attendance));
            return;
        }
        if (!isSundry(attendance)) {
            remove(existing, reason, describe(oldValues, newValues), user);
            return;
        }
        existing.setEstateId(attendance.getEstateId());
        sundryRecordRepository.save(existing);
        SundryRecordChange change = history(existing, SundryChangeAction.UPDATED, user);
        change.setOldDayType(existing.getDayType());
        change.setNewDayType(existing.getDayType());
        change.setChangeReason(reason);
        change.setDetails(describe(oldValues, newValues));
        sundryRecordChangeRepository.save(change);
    }

    /** Before an attendance is deleted: its Sundry Record goes too, and the removal is kept in the history. */
    public void beforeDelete(UUID attendanceId, String reason, AppUser user) {
        sundryRecordRepository.findByAttendanceId(attendanceId)
                .ifPresent(record -> remove(record, reason, "Attendance deleted", user));
    }

    // ---- The Sundry Records window ----

    @Transactional(readOnly = true)
    public List<SundryRecordDto> search(LocalDate dateFrom, LocalDate dateTo, String employeeCode, String estateId,
                                        String divisionCode, String workType, DayClassification dayType) {
        // SR-01
        if (dateFrom == null || dateTo == null) {
            throw new IllegalArgumentException(SundryMessages.SR_01_DATES_REQUIRED);
        }
        if (dateFrom.isAfter(dateTo)) {
            throw new IllegalArgumentException(SundryMessages.SR_01_DATES);
        }
        return sundryRecordRepository.search(dateFrom, dateTo, term(employeeCode), term(estateId),
                        term(divisionCode), term(workType)).stream()
                // Filtered here: Postgres can't type a null enum parameter in "IS NULL OR"
                .filter(record -> dayType == null || record.getDayType() == dayType)
                .map(SundryRecordDto::from)
                .toList();
    }

    /** Change Day (2.11 C). SR-03 is the grant on the endpoint. */
    @Transactional
    public SundryRecordDto changeDay(Long sundryId, ChangeSundryDayRequest request) {
        AppUser user = userService.getCurrentUser();
        SundryRecord record = findVisible(sundryId);
        // SR-06
        if (request.rowVersion() == null || !request.rowVersion().equals(record.getRowVersion())) {
            throw new ObjectOptimisticLockingFailureException(SundryRecord.class, sundryId);
        }
        if (request.dayType() == null) {
            throw new IllegalArgumentException(SundryMessages.DAY_REQUIRED);
        }
        // SR-05
        if (request.dayType() == record.getDayType()) {
            throw new IllegalArgumentException(SundryMessages.SR_05_SAME_DAY);
        }
        // SR-04
        if (!StringUtils.hasText(request.changeReason())) {
            throw new IllegalArgumentException(SundryMessages.SR_04_REASON);
        }
        String reason = request.changeReason().trim();
        if (reason.length() > MAX_REASON_LENGTH) {
            throw new IllegalArgumentException("Change Reason must be at most " + MAX_REASON_LENGTH + " characters.");
        }

        SundryRecordChange change = history(record, SundryChangeAction.CHANGE_DAY, user);
        change.setOldDayType(record.getDayType());
        change.setNewDayType(request.dayType());
        change.setChangeReason(reason);
        record.setDayType(request.dayType());
        record.setChangedBy(user);
        record.setChangedAt(clock.instant());
        record.setChangeReason(reason);
        // The record and its history row are saved together
        SundryRecord saved = sundryRecordRepository.saveAndFlush(record);
        sundryRecordChangeRepository.save(change);
        return SundryRecordDto.from(saved);
    }

    @Transactional(readOnly = true)
    public List<SundryRecordChangeDto> getHistory(Long sundryId) {
        findVisible(sundryId);
        return sundryRecordChangeRepository.findHistory(sundryId).stream()
                .map(SundryRecordChangeDto::from)
                .toList();
    }

    /** Worker filter suggestions: workers with sundry records at the user's sites. */
    @Transactional(readOnly = true)
    public List<FilterOptionDto> getWorkerOptions(String search) {
        return sundryRecordRepository.findWorkerOptions(FilterOptionDto.searchTerm(search),
                        PageRequest.of(0, FilterOptionDto.WORKER_LIMIT))
                .stream().map(FilterOptionDto::of).toList();
    }

    // ---- Helpers ----

    private SundryRecord findVisible(Long sundryId) {
        return sundryRecordRepository.findVisibleById(sundryId)
                .orElseThrow(() -> new IllegalArgumentException(SundryMessages.NOT_FOUND));
    }

    private void remove(SundryRecord record, String reason, String details, AppUser user) {
        SundryRecordChange change = history(record, SundryChangeAction.REMOVED, user);
        change.setOldDayType(record.getDayType());
        change.setChangeReason(reason);
        change.setDetails(details);
        sundryRecordChangeRepository.save(change);
        sundryRecordRepository.delete(record);
        sundryRecordRepository.flush();
    }

    private static boolean isSundry(Attendance attendance) {
        return attendance.getWorkType() != null && !attendance.getWorkType().isWeighingRequired();
    }

    private static SundryRecord newRecord(Attendance attendance) {
        SundryRecord record = new SundryRecord();
        record.setAttendanceId(attendance.getAttendanceId());
        record.setAttendance(attendance);
        record.setEstateId(attendance.getEstateId());
        record.setDayType(DayClassification.FULL_DAY);
        return record;
    }

    private static SundryRecordChange history(SundryRecord record, SundryChangeAction action, AppUser user) {
        SundryRecordChange change = new SundryRecordChange();
        change.setSundryId(record.getId());
        change.setAttendanceId(record.getAttendanceId());
        change.setEstateId(record.getEstateId());
        change.setAction(action);
        change.setChangedBy(user);
        return change;
    }

    // "Work Type: WEEDING to PRUNING; Field: F1 to F2"
    private static String describe(AttendanceSnapshot oldValues, AttendanceSnapshot newValues) {
        if (oldValues == null || newValues == null) {
            return null;
        }
        List<String> parts = new ArrayList<>();
        addChange(parts, "Site", oldValues.estateId(), newValues.estateId());
        addChange(parts, "Work Type", oldValues.workType(), newValues.workType());
        addChange(parts, "Division", oldValues.divisionCode(), newValues.divisionCode());
        addChange(parts, "Field", oldValues.fieldCode(), newValues.fieldCode());
        addChange(parts, "Category", String.valueOf(oldValues.attendanceCategory()),
                String.valueOf(newValues.attendanceCategory()));
        String details = String.join("; ", parts);
        return details.length() <= MAX_DETAILS_LENGTH ? details : details.substring(0, MAX_DETAILS_LENGTH);
    }

    private static void addChange(List<String> parts, String label, String from, String to) {
        if (!Objects.equals(from, to)) {
            parts.add(label + ": " + from + " to " + to);
        }
    }

    private static String term(String value) {
        return StringUtils.hasText(value) ? value.trim() : "";
    }
}
