package com.atrum.agrum.weight;

import com.atrum.agrum.attendance.AttendanceCategory;
import com.atrum.agrum.user.UserService;
import com.atrum.agrum.weight.dto.DailyWeightSummarySearchRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class DailyWeightSummaryServiceTest {

    private static final Instant NOW = Instant.parse("2026-10-24T16:30:00Z");
    private static final LocalDate TODAY = LocalDate.of(2026, 10, 24);

    @Mock
    private DailyWeightSummaryRepository dailyWeightSummaryRepository;
    @Mock
    private DivisionDailyTotalRepository divisionDailyTotalRepository;
    @Mock
    private JobRunStateRepository jobRunStateRepository;
    @Mock
    private UserService userService;

    private DailyWeightSummaryService service;

    @BeforeEach
    void setUp() {
        service = new DailyWeightSummaryService(dailyWeightSummaryRepository, divisionDailyTotalRepository,
                jobRunStateRepository,
                userService, Clock.fixed(NOW, ZoneId.of("Asia/Colombo")));
    }

    @Test
    @SuppressWarnings("unchecked")
    void TC71_TC72_TC73_rebuild_replacesTheDateWithClassifiedRows() {
        // Site norms (CR-06): Day Calculation 24; Overweight full-day 17, half-day 9. No variance (CR-02)
        when(dailyWeightSummaryRepository.calculateTotals(TODAY)).thenReturn(List.of(
                total("E001", 2, "25.00"),
                total("E002", 2, "17.00"),
                total("E003", 1, "7.00")));

        assertThat(service.rebuild(TODAY, NOW)).isEqualTo(3);

        InOrder order = inOrder(dailyWeightSummaryRepository);
        order.verify(dailyWeightSummaryRepository).deleteForDate(TODAY);
        ArgumentCaptor<List<DailyWeightSummary>> saved = ArgumentCaptor.forClass(List.class);
        order.verify(dailyWeightSummaryRepository).saveAll(saved.capture());

        DailyWeightSummary e001 = saved.getValue().get(0);
        assertThat(e001.getSummaryDate()).isEqualTo(TODAY);
        assertThat(e001.getEstateId()).isEqualTo("S01");
        assertThat(e001.getAttendanceCategory()).isEqualTo(AttendanceCategory.REGULAR);
        assertThat(e001.getTransactionCount()).isEqualTo(2);
        assertThat(e001.getDailyTotalKg()).isEqualTo("25.00");
        assertThat(e001.getDayClassification()).isEqualTo(DayClassification.FULL_DAY);
        assertThat(e001.getOverweightKg()).isEqualTo("8.00");
        assertThat(e001.getCalculatedAt()).isEqualTo(NOW);

        DailyWeightSummary e002 = saved.getValue().get(1);
        assertThat(e002.getDayClassification()).isEqualTo(DayClassification.HALF_DAY);
        assertThat(e002.getOverweightKg()).isEqualTo("8.00");

        DailyWeightSummary e003 = saved.getValue().get(2);
        assertThat(e003.getDayClassification()).isEqualTo(DayClassification.HALF_DAY);
        assertThat(e003.getOverweightKg()).isEqualTo("0.00");
    }

    @Test
    @SuppressWarnings("unchecked")
    void TC110_rebuild_writesEachDivisionsTotalWithItsVarianceAndZeroRows() {
        when(divisionDailyTotalRepository.calculateTotals(TODAY)).thenReturn(List.of(
                division("D1", "2.00", 10, 25, "250.00"),
                division("D2", "-2.00", 1, 1, "180.40"),
                division("D3", "1.50", 0, 0, "0")));

        service.rebuild(TODAY, NOW);

        InOrder order = inOrder(divisionDailyTotalRepository);
        order.verify(divisionDailyTotalRepository).deleteForDate(TODAY);
        ArgumentCaptor<List<DivisionDailyTotal>> saved = ArgumentCaptor.forClass(List.class);
        order.verify(divisionDailyTotalRepository).saveAll(saved.capture());

        DivisionDailyTotal d1 = saved.getValue().get(0);
        assertThat(d1.getSummaryDate()).isEqualTo(TODAY);
        assertThat(d1.getWorkerCount()).isEqualTo(10);
        assertThat(d1.getTransactionCount()).isEqualTo(25);
        assertThat(d1.getTotalWeightKg()).isEqualTo("250.00");
        assertThat(d1.getVarianceKg()).isEqualTo("5.00");
        assertThat(d1.getTotalAfterVarianceKg()).isEqualTo("255.00");
        assertThat(d1.getCalculatedAt()).isEqualTo(NOW);

        DivisionDailyTotal d2 = saved.getValue().get(1);
        assertThat(d2.getVarianceKg()).isEqualTo("-3.61");
        assertThat(d2.getTotalAfterVarianceKg()).isEqualTo("176.79");

        // G: a division with nothing weighed still gets a row, with zeros
        DivisionDailyTotal d3 = saved.getValue().get(2);
        assertThat(d3.getTotalWeightKg()).isEqualTo("0.00");
        assertThat(d3.getVarianceKg()).isEqualTo("0.00");
        assertThat(d3.getTotalAfterVarianceKg()).isEqualTo("0.00");
    }

    @Test
    void search_defaultsToYesterday() {
        service.search(new DailyWeightSummarySearchRequest(null, null, null, null, null, null, null));

        verify(dailyWeightSummaryRepository).search(eq(TODAY.minusDays(1)), eq(TODAY.minusDays(1)),
                anyString(), anyString(), anyString(), anyString(), anyString());
    }

    @Test
    void DS01_dateFromAfterDateTo_isRejected() {
        assertThatThrownBy(() -> service.search(
                new DailyWeightSummarySearchRequest(TODAY, TODAY.minusDays(1), null, null, null, null, null)))
                .hasMessage(WeightMessages.DS_01_DATES);
    }

    private static DailyWeightSummaryRepository.DailyTotal total(String employeeCode, long count, String kg) {
        return new DailyWeightSummaryRepository.DailyTotal() {
            public String getEmployeeCode() { return employeeCode; }
            public String getEstateId() { return "S01"; }
            public String getDivisionCode() { return "D1"; }
            public String getFieldCode() { return "CP1"; }
            public String getWorkTypeCode() { return "PLUCKING"; }
            public String getAttendanceCategory() { return "REGULAR"; }
            public Long getTransactionCount() { return count; }
            public BigDecimal getDailyTotalKg() { return new BigDecimal(kg); }
            public BigDecimal getDayFullNormKg() { return new BigDecimal("24.00"); }
            public BigDecimal getOwFullNormKg() { return new BigDecimal("17.00"); }
            public BigDecimal getOwHalfNormKg() { return new BigDecimal("9.00"); }
        };
    }

    private static DivisionDailyTotalRepository.DivisionTotal division(String code, String variance, long workers,
                                                                        long transactions, String kg) {
        return new DivisionDailyTotalRepository.DivisionTotal() {
            public String getEstateId() { return "S01"; }
            public String getDivisionCode() { return code; }
            public BigDecimal getVariancePercent() { return new BigDecimal(variance); }
            public Long getWorkerCount() { return workers; }
            public Long getTransactionCount() { return transactions; }
            public BigDecimal getTotalWeightKg() { return new BigDecimal(kg); }
        };
    }
}
