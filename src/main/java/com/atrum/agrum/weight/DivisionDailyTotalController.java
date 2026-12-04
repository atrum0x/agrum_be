package com.atrum.agrum.weight;

import com.atrum.agrum.security.ProjectionGroup;
import com.atrum.agrum.weight.dto.DivisionDailyTotalResultDto;
import io.swagger.v3.oas.annotations.Operation;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

/**
 * "Division Daily Total" (FSD v2.8 section 2.10): read-only results of the 10 pm run
 * (DD-03 = the grant on this endpoint). Recalculating uses the Daily Weight Summary's endpoint.
 */
@ProjectionGroup("Division Daily Total")
@RestController
@RequestMapping("/api/division-daily-totals")
@RequiredArgsConstructor
public class DivisionDailyTotalController {

    private final DivisionDailyTotalService divisionDailyTotalService;

    @Operation(summary = "Search the division daily totals (total weight per division, with the division's variance) at the user's sites")
    @GetMapping
    public ResponseEntity<DivisionDailyTotalResultDto> searchDivisionDailyTotals(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFrom,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateTo,
            @RequestParam(required = false) String estateId,
            @RequestParam(required = false) String divisionCode) {
        return ResponseEntity.ok(divisionDailyTotalService.search(dateFrom, dateTo, estateId, divisionCode));
    }
}
