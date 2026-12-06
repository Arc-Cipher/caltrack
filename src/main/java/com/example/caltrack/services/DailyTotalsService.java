package com.example.caltrack.services;

import com.example.caltrack.dto.DailyTotalsDto;
import com.example.caltrack.dto.DailyTotalsProjection;
import com.example.caltrack.repository.FoodlogRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * Must stay a separate bean from FoodlogService: @Cacheable only works when the
 * method is called through the Spring proxy, not from inside the same class.
 */
@Service
@RequiredArgsConstructor
public class DailyTotalsService {

    private final FoodlogRepository foodlogRepository;

    @Cacheable(value = "dailyTotals", key = "#username + ':' + #date")
    @Transactional(readOnly = true)
    public DailyTotalsDto getTotals(String username, LocalDate date) {
        LocalDateTime startOfDay = date.atStartOfDay();
        LocalDateTime endOfDay = date.atTime(LocalTime.MAX);

        DailyTotalsProjection totals = foodlogRepository.getDailyTotals(username, startOfDay, endOfDay);

        return DailyTotalsDto.builder()
                .consumedCalories(valueOrZero(totals != null ? totals.getConsumedCalories() : null))
                .totalProteinGrams(valueOrZero(totals != null ? totals.getTotalProtein() : null))
                .totalCarbsGrams(valueOrZero(totals != null ? totals.getTotalCarbs() : null))
                .totalFatGrams(valueOrZero(totals != null ? totals.getTotalFat() : null))
                .build();
    }

    private double valueOrZero(Double value) {
        return value != null ? value : 0.0;
    }
}