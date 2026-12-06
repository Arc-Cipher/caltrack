package com.example.caltrack.controller;

import com.example.caltrack.dto.DailySummaryDto;
import com.example.caltrack.dto.FoodSearchDto;
import com.example.caltrack.dto.createfoodlogdto;
import com.example.caltrack.dto.foodlogresponsedto;
import com.example.caltrack.services.FoodlogService;
import com.example.caltrack.services.RateLimitService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/v1/food-logs")
@RequiredArgsConstructor
public class FoodlogController {

    private final FoodlogService foodLogService;
    private final RateLimitService rateLimitService;

    @GetMapping("/summary")
    public ResponseEntity<DailySummaryDto> getDailySummary(
            Principal principal,
            @RequestParam(value = "date", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {

        LocalDate queryDate = (date != null) ? date : LocalDate.now();
        return ResponseEntity.ok(foodLogService.getDailySummary(principal.getName(), queryDate));
    }

    @GetMapping("/search")
    public ResponseEntity<List<FoodSearchDto>> searchFoods(Principal principal,
                                                           @RequestParam("q") String query) {
        rateLimitService.check("search:" + principal.getName(), 20, Duration.ofMinutes(1));
        return ResponseEntity.ok(foodLogService.searchFoods(query));
    }

    @PostMapping
    public ResponseEntity<foodlogresponsedto> createLog(
            Principal principal,
            @Valid @RequestBody createfoodlogdto dto) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(foodLogService.createFoodLog(dto, principal.getName()));
    }

    @GetMapping
    public ResponseEntity<List<foodlogresponsedto>> getUserLogs(
            Principal principal,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return ResponseEntity.ok(foodLogService.showuserlog(principal.getName(), date));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<foodlogresponsedto> deleteUserLog(
            Principal principal,
            @PathVariable Long id) {
        return ResponseEntity.ok(foodLogService.deleteuserlog(principal.getName(),id ));
    }
}