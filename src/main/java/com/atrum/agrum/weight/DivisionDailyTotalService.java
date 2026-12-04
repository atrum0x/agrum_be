package com.atrum.agrum.weight;

import com.atrum.agrum.weight.dto.DivisionDailyTotalDto;
import com.atrum.agrum.weight.dto.DivisionDailyTotalResultDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * Division Daily Total (FSD v2.8 section 2.10): the read-only window. The rows are written by the
 * 10 pm run in DailyWeightSummaryService.rebuild. Limited to the user's visible sites (DD-02).
 */
@Service
@RequiredArgsConstructor
public class DivisionDailyTotalService {

    private final DivisionDailyTotalRepository divisionDailyTotalRepository;
    private final JobRunStateRepository jobRunStateRepository;

    @Transactional(readOnly = true)
    public DivisionDailyTotalResultDto search(LocalDate dateFrom, LocalDate dateTo, String estateId,
                                              String divisionCode) {
        // DD-01
        if (dateFrom == null || dateTo == null) {
            throw new IllegalArgumentException(WeightMessages.DD_01_DATES_REQUIRED);
        }
        if (dateFrom.isAfter(dateTo)) {
            throw new IllegalArgumentException(WeightMessages.DS_01_DATES);
        }
        List<DivisionDailyTotalDto> rows = divisionDailyTotalRepository.search(dateFrom, dateTo,
                        term(estateId), term(divisionCode)).stream()
                .map(DivisionDailyTotalDto::from)
                .toList();
        Instant lastCalculatedAt = jobRunStateRepository.findById(DailyWeightSummaryService.JOB_NAME)
                .map(JobRunState::getLastSuccessAt)
                .orElse(null);
        return new DivisionDailyTotalResultDto(lastCalculatedAt, rows);
    }

    private static String term(String value) {
        return StringUtils.hasText(value) ? value.trim() : "";
    }
}
