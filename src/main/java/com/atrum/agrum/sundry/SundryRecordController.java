package com.atrum.agrum.sundry;

import com.atrum.agrum.common.dto.FilterOptionDto;
import com.atrum.agrum.security.ProjectionGroup;
import com.atrum.agrum.sundry.dto.ChangeSundryDayRequest;
import com.atrum.agrum.sundry.dto.SundryRecordChangeDto;
import com.atrum.agrum.sundry.dto.SundryRecordDto;
import com.atrum.agrum.weight.DayClassification;
import io.swagger.v3.oas.annotations.Operation;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

/**
 * "Sundry Records" (FSD v2.8 section 2.11, CR-04). Change Day is its own grant (SR-03, the special
 * permission "Change the day of a sundry record").
 */
@ProjectionGroup("Sundry Records")
@RestController
@RequestMapping("/api/sundry-records")
@RequiredArgsConstructor
public class SundryRecordController {

    private final SundryRecordService sundryRecordService;

    @Operation(summary = "Search sundry records (attendance for work that is not weighed) at the user's sites. Needed to open Sundry Records")
    @GetMapping
    public ResponseEntity<List<SundryRecordDto>> searchSundryRecords(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFrom,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateTo,
            @RequestParam(required = false) String employeeCode,
            @RequestParam(required = false) String estateId,
            @RequestParam(required = false) String divisionCode,
            @RequestParam(required = false) String workType,
            @RequestParam(required = false) DayClassification dayType) {
        return ResponseEntity.ok(sundryRecordService.search(dateFrom, dateTo, employeeCode, estateId, divisionCode,
                workType, dayType));
    }

    @Operation(summary = "Worker suggestions for the Sundry Records filter (code and name only). Give with the sundry search")
    @GetMapping("/filter-options/workers")
    public ResponseEntity<List<FilterOptionDto>> getSundryWorkerOptions(@RequestParam(required = false) String search) {
        return ResponseEntity.ok(sundryRecordService.getWorkerOptions(search));
    }

    @Operation(summary = "Change the day of a sundry record (Full Day / Half Day) with a reason")
    @PostMapping("/{sundryId}/change-day")
    public ResponseEntity<SundryRecordDto> changeSundryDay(
            @PathVariable Long sundryId,
            @RequestBody ChangeSundryDayRequest request) {
        return ResponseEntity.ok(sundryRecordService.changeDay(sundryId, request));
    }

    @Operation(summary = "View the history of a sundry record: Day changes and attendance corrections")
    @GetMapping("/{sundryId}/history")
    public ResponseEntity<List<SundryRecordChangeDto>> getSundryRecordHistory(@PathVariable Long sundryId) {
        return ResponseEntity.ok(sundryRecordService.getHistory(sundryId));
    }
}
