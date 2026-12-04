package com.atrum.agrum.sundry;

import com.atrum.agrum.attendance.Attendance;
import com.atrum.agrum.attendance.AttendanceCategory;
import com.atrum.agrum.attendance.dto.AttendanceSnapshot;
import com.atrum.agrum.division.Division;
import com.atrum.agrum.employee.Employee;
import com.atrum.agrum.estate.Estate;
import com.atrum.agrum.field.Field;
import com.atrum.agrum.sundry.dto.ChangeSundryDayRequest;
import com.atrum.agrum.sundry.dto.SundryRecordDto;
import com.atrum.agrum.user.AppUser;
import com.atrum.agrum.user.UserService;
import com.atrum.agrum.weight.DayClassification;
import com.atrum.agrum.workType.WorkType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.orm.ObjectOptimisticLockingFailureException;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Sundry Records (FSD v2.8 section 2.11, CR-04): created with attendance for work that is not weighed,
 * Change Day (TC-116, TC-117, SR-04..SR-06), and following Correct Attendance and Delete.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class SundryRecordServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-04T04:30:00Z");
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 4);

    @Mock
    private SundryRecordRepository sundryRecordRepository;
    @Mock
    private SundryRecordChangeRepository sundryRecordChangeRepository;
    @Mock
    private UserService userService;

    private SundryRecordService service;
    private AppUser admin;
    private Attendance weeding;
    private SundryRecord record;

    @BeforeEach
    void setUp() {
        service = new SundryRecordService(sundryRecordRepository, sundryRecordChangeRepository, userService,
                Clock.fixed(NOW, ZoneId.of("Asia/Colombo")));
        admin = new AppUser();
        admin.setUsername("ADMIN1");
        when(userService.getCurrentUser()).thenReturn(admin);

        weeding = attendance(workType("WEEDING", false));
        record = new SundryRecord();
        record.setId(5L);
        record.setAttendanceId(weeding.getAttendanceId());
        record.setAttendance(weeding);
        record.setEstateId("S01");
        record.setRowVersion(0);
        when(sundryRecordRepository.findVisibleById(5L)).thenReturn(Optional.of(record));
        when(sundryRecordRepository.findByAttendanceId(weeding.getAttendanceId())).thenReturn(Optional.of(record));
        when(sundryRecordRepository.saveAndFlush(any())).thenAnswer(call -> call.getArgument(0));
    }

    @Test
    @SuppressWarnings("unchecked")
    void TC114_onlyAttendanceForWorkThatIsNotWeighedGetsASundryRecordAsFullDay() {
        Attendance plucking = attendance(workType("PLUCKING", true));

        service.createFor(List.of(plucking, weeding));

        ArgumentCaptor<List<SundryRecord>> saved = ArgumentCaptor.forClass(List.class);
        verify(sundryRecordRepository).saveAll(saved.capture());
        assertThat(saved.getValue()).singleElement().satisfies(created -> {
            assertThat(created.getAttendanceId()).isEqualTo(weeding.getAttendanceId());
            assertThat(created.getEstateId()).isEqualTo("S01");
            assertThat(created.getDayType()).isEqualTo(DayClassification.FULL_DAY);
        });
    }

    @Test
    void onlyWeighedAttendance_savesNothing() {
        service.createFor(List.of(attendance(workType("PLUCKING", true))));

        verify(sundryRecordRepository, never()).saveAll(anyList());
    }

    @Test
    void TC116_changeDayToHalfDaySavesWhoWhenWhyAndAHistoryRow() {
        SundryRecordDto changed = service.changeDay(5L,
                new ChangeSundryDayRequest(DayClassification.HALF_DAY, "  Left at noon  ", 0));

        assertThat(changed.dayType()).isEqualTo(DayClassification.HALF_DAY);
        assertThat(changed.changedBy()).isEqualTo("ADMIN1");
        assertThat(changed.changedAt()).isEqualTo(NOW);
        assertThat(changed.changeReason()).isEqualTo("Left at noon");
        SundryRecordChange history = savedChange();
        assertThat(history.getAction()).isEqualTo(SundryChangeAction.CHANGE_DAY);
        assertThat(history.getSundryId()).isEqualTo(5L);
        assertThat(history.getOldDayType()).isEqualTo(DayClassification.FULL_DAY);
        assertThat(history.getNewDayType()).isEqualTo(DayClassification.HALF_DAY);
        assertThat(history.getChangeReason()).isEqualTo("Left at noon");
        assertThat(history.getChangedBy()).isSameAs(admin);
    }

    @Test
    void TC117_SR04_changeDayWithoutAReason_isRefused() {
        assertThatThrownBy(() -> service.changeDay(5L, new ChangeSundryDayRequest(DayClassification.HALF_DAY, " ", 0)))
                .hasMessage(SundryMessages.SR_04_REASON);
        assertThatThrownBy(() -> service.changeDay(5L,
                new ChangeSundryDayRequest(DayClassification.HALF_DAY, "x".repeat(301), 0)))
                .hasMessageContaining("at most 300");
        assertThat(record.getDayType()).isEqualTo(DayClassification.FULL_DAY);
        verify(sundryRecordChangeRepository, never()).save(any());
    }

    @Test
    void SR05_theSameDay_isRefused() {
        assertThatThrownBy(() -> service.changeDay(5L, new ChangeSundryDayRequest(DayClassification.FULL_DAY, "x", 0)))
                .hasMessage(SundryMessages.SR_05_SAME_DAY);
    }

    @Test
    void SR06_recordChangedSinceItWasOpened_isRefused() {
        assertThatThrownBy(() -> service.changeDay(5L, new ChangeSundryDayRequest(DayClassification.HALF_DAY, "x", 1)))
                .isInstanceOf(ObjectOptimisticLockingFailureException.class);
    }

    @Test
    void SR02_aRecordAtASiteTheUserCannotSee_isNotFound() {
        when(sundryRecordRepository.findVisibleById(9L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.changeDay(9L, new ChangeSundryDayRequest(DayClassification.HALF_DAY, "x", 0)))
                .hasMessage(SundryMessages.NOT_FOUND);
        assertThatThrownBy(() -> service.getHistory(9L)).hasMessage(SundryMessages.NOT_FOUND);
    }

    @Test
    void SR01_datesAreMandatoryAndInOrder() {
        assertThatThrownBy(() -> service.search(null, TODAY, null, null, null, null, null))
                .hasMessage(SundryMessages.SR_01_DATES_REQUIRED);
        assertThatThrownBy(() -> service.search(TODAY, TODAY.minusDays(1), null, null, null, null, null))
                .hasMessage(SundryMessages.SR_01_DATES);
    }

    @Test
    void searchFiltersByDay() {
        record.setDayType(DayClassification.HALF_DAY);
        when(sundryRecordRepository.search(TODAY, TODAY, "", "S01", "", "")).thenReturn(List.of(record));

        assertThat(service.search(TODAY, TODAY, null, " S01 ", null, null, DayClassification.HALF_DAY)).hasSize(1);
        assertThat(service.search(TODAY, TODAY, null, "S01", null, null, DayClassification.FULL_DAY)).isEmpty();
        assertThat(service.search(TODAY, TODAY, null, "S01", null, null, null)).hasSize(1);
    }

    @Test
    void correctionToAnotherSundryWorkType_updatesTheRecordAndKeepsItsDay() {
        record.setDayType(DayClassification.HALF_DAY);
        AttendanceSnapshot before = AttendanceSnapshot.of(weeding);
        weeding.setWorkType(workType("PRUNING", false));

        service.afterCorrection(weeding, before, AttendanceSnapshot.of(weeding), "Was pruning", admin);

        assertThat(record.getDayType()).isEqualTo(DayClassification.HALF_DAY);
        verify(sundryRecordRepository).save(record);
        SundryRecordChange history = savedChange();
        assertThat(history.getAction()).isEqualTo(SundryChangeAction.UPDATED);
        assertThat(history.getDetails()).isEqualTo("Work Type: WEEDING to PRUNING");
        assertThat(history.getChangeReason()).isEqualTo("Was pruning");
    }

    @Test
    void correctionToAWeighedWorkType_removesTheRecordAndKeepsTheRemovalInTheHistory() {
        AttendanceSnapshot before = AttendanceSnapshot.of(weeding);
        weeding.setWorkType(workType("PLUCKING", true));

        service.afterCorrection(weeding, before, AttendanceSnapshot.of(weeding), "Was plucking", admin);

        verify(sundryRecordRepository).delete(record);
        SundryRecordChange history = savedChange();
        assertThat(history.getAction()).isEqualTo(SundryChangeAction.REMOVED);
        assertThat(history.getSundryId()).isEqualTo(5L);
        assertThat(history.getOldDayType()).isEqualTo(DayClassification.FULL_DAY);
    }

    @Test
    void correctionFromAWeighedWorkType_createsARecordAsFullDay() {
        Attendance plucking = attendance(workType("WEEDING", false));
        when(sundryRecordRepository.findByAttendanceId(plucking.getAttendanceId())).thenReturn(Optional.empty());

        service.afterCorrection(plucking, null, null, "Was weeding", admin);

        verify(sundryRecordRepository).saveAll(anyList());
    }

    @Test
    void deletingTheAttendanceRemovesItsRecord() {
        service.beforeDelete(weeding.getAttendanceId(), "Wrong worker", admin);

        verify(sundryRecordRepository).delete(record);
        SundryRecordChange history = savedChange();
        assertThat(history.getAction()).isEqualTo(SundryChangeAction.REMOVED);
        assertThat(history.getDetails()).isEqualTo("Attendance deleted");
        assertThat(history.getChangeReason()).isEqualTo("Wrong worker");
    }

    private SundryRecordChange savedChange() {
        ArgumentCaptor<SundryRecordChange> captor = ArgumentCaptor.forClass(SundryRecordChange.class);
        verify(sundryRecordChangeRepository).save(captor.capture());
        return captor.getValue();
    }

    private static WorkType workType(String code, boolean weighed) {
        WorkType workType = new WorkType();
        workType.setEstateId("S01");
        workType.setWorkTypeCode(code);
        workType.setName(code.charAt(0) + code.substring(1).toLowerCase());
        workType.setWeighingRequired(weighed);
        return workType;
    }

    private static Attendance attendance(WorkType workType) {
        Estate s01 = new Estate();
        s01.setId("S01");
        s01.setName("Site S01");
        Division d1 = new Division();
        d1.setEstateId("S01");
        d1.setDivisionCode("D1");
        Field f1 = new Field();
        f1.setFieldCode("F1");
        f1.setDivision(d1);
        Employee employee = new Employee();
        employee.setEmployeeCode("E001");
        AppUser recorder = new AppUser();
        recorder.setUsername("SUP01");

        Attendance attendance = new Attendance();
        attendance.setAttendanceId(UUID.randomUUID());
        attendance.setAttendanceDate(TODAY);
        attendance.setEmployee(employee);
        attendance.setEstateId("S01");
        attendance.setEstate(s01);
        attendance.setWorkType(workType);
        attendance.setDivision(d1);
        attendance.setField(f1);
        attendance.setAttendanceCategory(AttendanceCategory.REGULAR);
        attendance.setRecordedBy(recorder);
        attendance.setRecordedAt(NOW);
        return attendance;
    }
}
