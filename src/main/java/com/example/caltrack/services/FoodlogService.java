package com.example.caltrack.services;

import com.example.caltrack.dto.*;
import com.example.caltrack.entity.CustomMealsEntity;
import com.example.caltrack.entity.FoodItemEntity;
import com.example.caltrack.entity.FoodLogEntity;
import com.example.caltrack.entity.ProfileEntity;
import com.example.caltrack.entity.UserEntity;
import com.example.caltrack.exception.ResourceNotFoundException;
import com.example.caltrack.exception.UnauthorizedAccessException;
import com.example.caltrack.exception.UserNotFoundException;
import com.example.caltrack.repository.CustomMealRepository;
import com.example.caltrack.repository.FoodItemRepository;
import com.example.caltrack.repository.FoodlogRepository;
import com.example.caltrack.repository.ProfileRepository;
import com.example.caltrack.repository.UserRepository;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

/**
 * Handles food log creation, retrieval, and daily macro summaries.
 * A food log entry is sourced from exactly one of two places:
 *   1. The USDA catalog (via a local cache in FoodItemEntity, falling back to the USDA API), or
 *   2. A user-created CustomMealsEntity.
 * Both sources store macros per 100g, so both are scaled the same way once resolved.
 */
@RequiredArgsConstructor
@Service
public class FoodlogService {

    private static final double USDA_BASE_SERVING_GRAMS = 100.0;

    private final ProfileRepository profileRepository;
    private final FoodlogRepository foodlogRepository;
    private final FoodItemRepository foodItemRepository;
    private final UserRepository userRepository;
    private final CustomMealRepository customMealRepository;

    @Value("${usda.api.key}")
    private String apiKey;

    @Value("${usda.api.url}")
    private String apiUrl;

    private final RestClient restClient = RestClient.create();

    // ------------------------------------------------------------------
    // Daily summary
    // ------------------------------------------------------------------

    @Cacheable(value = "dailySummary", key = "#username + ':' + #date")
    @Transactional
    public DailySummaryDto getDailySummary(String username, LocalDate date) {
        LocalDateTime startOfDay = date.atStartOfDay();
        LocalDateTime endOfDay = date.atTime(LocalTime.MAX);

        ProfileEntity profile = profileRepository.findById(username)
                .orElseThrow(() -> new ResourceNotFoundException("Profile not found for user: " + username));

        int targetCalories = (profile.getTargetCalories() != null) ? profile.getTargetCalories() : 0;

        DailyTotalsProjection totals = foodlogRepository.getDailyTotals(username, startOfDay, endOfDay);

        double consumedCalories = valueOrZero(totals != null ? totals.getConsumedCalories() : null);
        double totalProtein     = valueOrZero(totals != null ? totals.getTotalProtein() : null);
        double totalCarbs       = valueOrZero(totals != null ? totals.getTotalCarbs() : null);
        double totalFat         = valueOrZero(totals != null ? totals.getTotalFat() : null);

        double remainingCalories = targetCalories - consumedCalories;

        return DailySummaryDto.builder()
                .date(date)
                .targetCalories(targetCalories)
                .consumedCalories(roundToOneDecimal(consumedCalories))
                .remainingCalories(roundToOneDecimal(remainingCalories))
                .totalProteinGrams(roundToOneDecimal(totalProtein))
                .totalCarbsGrams(roundToOneDecimal(totalCarbs))
                .totalFatGrams(roundToOneDecimal(totalFat))
                .build();
    }

    private double valueOrZero(Double value) {
        return value != null ? value : 0.0;
    }

    private double roundToOneDecimal(double value) {
        return Math.round(value * 10.0) / 10.0;
    }

    // ------------------------------------------------------------------
    // Create food log (catalog OR custom meal)
    // ------------------------------------------------------------------

    @CacheEvict(value = "dailySummary", allEntries = true)
    @Transactional
    public foodlogresponsedto createFoodLog(createfoodlogdto dto, String username) {
        UserEntity user = userRepository.findById(username)
                .orElseThrow(() -> new UserNotFoundException("User not found: " + username));

        validateSingleSource(dto);

        double multiplier = dto.getAmount() / USDA_BASE_SERVING_GRAMS;

        FoodLogEntity log = new FoodLogEntity();
        log.setUser(user);
        log.setAmount(dto.getAmount());
        log.setMealType(dto.getMealType());
        log.setDateTime(LocalDateTime.now());

        if (dto.getCustomMealId() != null) {
            applyCustomMealSource(log, dto.getCustomMealId(), username, multiplier);
        } else {
            applyCatalogSource(log, dto, multiplier);
        }

        FoodLogEntity savedLog = foodlogRepository.save(log);
        return mapToDto(savedLog);
    }

    /**
     * Exactly one source must be provided: a custom meal, or a catalog lookup
     * (fdcId and/or foodName). Anything else is a client error.
     */
    private void validateSingleSource(createfoodlogdto dto) {
        boolean hasCustomMeal = dto.getCustomMealId() != null;
        boolean hasCatalogSource = dto.getFdcId() != null
                || (dto.getFoodName() != null && !dto.getFoodName().isBlank());

        if (hasCustomMeal == hasCatalogSource) {
            throw new IllegalArgumentException(
                    "Provide either a customMealId, or an fdcId/foodName for catalog lookup — not both, not neither.");
        }
    }

    private void applyCustomMealSource(FoodLogEntity log, Long customMealId, String username, double multiplier) {
        CustomMealsEntity meal = customMealRepository.findByIdAndUserUsername(customMealId, username)
                .orElseThrow(() -> new ResourceNotFoundException("Custom meal not found: " + customMealId));

        log.setCustomMeal(meal);
        log.setCalories(meal.getCalories() * multiplier);
        log.setProteinGrams(meal.getProtein100Grams() * multiplier);
        log.setCarbsGrams(meal.getCarbs100Grams() * multiplier);
        log.setFatGrams(meal.getFat100Grams() * multiplier);
    }

    private void applyCatalogSource(FoodLogEntity log, createfoodlogdto dto, double multiplier) {
        FoodItemEntity foodItem = resolveCatalogFoodItem(dto);

        log.setFoodItem(foodItem);
        log.setCalories(foodItem.getCalories() * multiplier);
        log.setProteinGrams(foodItem.getProteinGrams() * multiplier);
        log.setCarbsGrams(foodItem.getCarbsGrams() * multiplier);
        log.setFatGrams(foodItem.getFatGrams() * multiplier);
    }

    /** Local cache first, then USDA API by fdcId, then USDA API by search text. */
    private FoodItemEntity resolveCatalogFoodItem(createfoodlogdto dto) {
        if (dto.getFdcId() != null) {
            return foodItemRepository.findById(dto.getFdcId())
                    .orElseGet(() -> fetchAndSaveByFdcId(dto.getFdcId()));
        }
        return fetchAndSaveFromUsda(dto.getFoodName());
    }

    // Direct USDA lookup by FDC ID fallback
    private FoodItemEntity fetchAndSaveByFdcId(Long fdcId) {
        UsdaSearchResponse response = restClient.get()
                .uri(apiUrl + "?query={query}&pageSize=10&api_key={apiKey}", fdcId.toString(), apiKey)
                .retrieve()
                .body(UsdaSearchResponse.class);

        if (response == null || response.foods() == null || response.foods().isEmpty()) {
            throw new ResourceNotFoundException("Food item not found on USDA with FDC ID: " + fdcId);
        }

        // Only accept an exact FDC ID match, never a guess
        UsdaSearchResponse.UsdaFoodItem usdaItem = response.foods().stream()
                .filter(item -> fdcId.equals(item.fdcId()))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Food not found on USDA with FDC ID: " + fdcId));

        FoodItemEntity newItem = toFoodItemEntity(usdaItem);
        return foodItemRepository.save(newItem);
    }

    // Text-query USDA lookup fallback
    private FoodItemEntity fetchAndSaveFromUsda(String query) {
        UsdaSearchResponse response = restClient.get()
                .uri(apiUrl + "?query={query}&pageSize=1&api_key={apiKey}", query, apiKey)
                .retrieve()
                .body(UsdaSearchResponse.class);

        if (response == null || response.foods() == null || response.foods().isEmpty()) {
            throw new ResourceNotFoundException("Food not found on USDA: " + query);
        }

        UsdaSearchResponse.UsdaFoodItem usdaItem = response.foods().get(0);
        FoodItemEntity newItem = toFoodItemEntity(usdaItem);
        return foodItemRepository.save(newItem);
    }

    // ------------------------------------------------------------------
    // Read / delete
    // ------------------------------------------------------------------

    public List<foodlogresponsedto> showuserlog(String username, LocalDate date) {
        if (!userRepository.existsById(username)) {
            throw new UserNotFoundException("User not found: " + username);
        }

        LocalDate targetDate = (date != null) ? date : LocalDate.now();
        LocalDateTime startOfDay = targetDate.atStartOfDay();
        LocalDateTime endOfDay = targetDate.atTime(LocalTime.MAX);

        return foodlogRepository.findByUserUsernameAndDateTimeBetween(username, startOfDay, endOfDay)
                .stream()
                .map(this::mapToDto)
                .toList();
    }

    @CacheEvict(value = "dailySummary", allEntries = true)
    @Transactional
    public foodlogresponsedto deleteuserlog(String username, Long id) {
        FoodLogEntity log = foodlogRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Food log not found with ID: " + id));

        if (!log.getUser().getUsername().equalsIgnoreCase(username)) {
            throw new UnauthorizedAccessException("Unauthorized: User " + username + " does not own log ID " + id);
        }

        foodlogresponsedto dto = mapToDto(log);
        foodlogRepository.delete(log);
        return dto;
    }

    // ------------------------------------------------------------------
    // Search (catalog only — custom meals aren't searched, they're picked from the user's own list)
    // ------------------------------------------------------------------

    public List<FoodSearchDto> searchFoods(String query) {
        List<FoodItemEntity> localResults = foodItemRepository.findByNameContainingIgnoreCase(query);

        if (!localResults.isEmpty()) {
            return localResults.stream()
                    .map(this::mapToSearchDto)
                    .toList();
        }

        UsdaSearchResponse response = restClient.get()
                .uri(apiUrl + "?query={query}&pageSize=10&api_key={apiKey}", query, apiKey)
                .retrieve()
                .body(UsdaSearchResponse.class);

        if (response == null || response.foods() == null || response.foods().isEmpty()) {
            return List.of();
        }

        // Write-through cache: persist USDA search results locally so subsequent logs/searches hit DB directly
        List<FoodItemEntity> entitiesToSave = response.foods().stream()
                .filter(item -> item.fdcId() != null)
                .map(this::toFoodItemEntity)
                .toList();

        List<FoodItemEntity> savedEntities = foodItemRepository.saveAll(entitiesToSave);

        return savedEntities.stream()
                .map(this::mapToSearchDto)
                .toList();
    }

    // ------------------------------------------------------------------
    // Mapping & Helpers
    // ------------------------------------------------------------------

    private FoodItemEntity toFoodItemEntity(UsdaSearchResponse.UsdaFoodItem usdaItem) {
        FoodItemEntity entity = new FoodItemEntity();
        entity.setFdcId(usdaItem.fdcId());
        entity.setName(usdaItem.description() != null ? usdaItem.description() : "Unknown");
        entity.setCalories(usdaItem.getCalories());
        entity.setProteinGrams(usdaItem.getProtein());
        entity.setCarbsGrams(usdaItem.getCarbs());
        entity.setFatGrams(usdaItem.getFat());
        return entity;
    }

    private FoodSearchDto mapToSearchDto(FoodItemEntity item) {
        return FoodSearchDto.builder()
                .fdcId(item.getFdcId())
                .name(item.getName())
                .calories(item.getCalories())
                .proteinGrams(item.getProteinGrams())
                .carbsGrams(item.getCarbsGrams())
                .fatGrams(item.getFatGrams())
                .build();
    }

    private foodlogresponsedto mapToDto(FoodLogEntity log) {
        foodlogresponsedto dto = new foodlogresponsedto();
        dto.setId(log.getId());
        dto.setAmount(log.getAmount());
        dto.setCalories(log.getCalories());
        dto.setProteinGrams(log.getProteinGrams());
        dto.setCarbsGrams(log.getCarbsGrams());
        dto.setFatGrams(log.getFatGrams());
        dto.setMealType(log.getMealType());
        dto.setDateTime(log.getDateTime());

        if (log.getFoodItem() != null) {
            dto.setFdcId(log.getFoodItem().getFdcId());
            dto.setFoodName(log.getFoodItem().getName());
        } else if (log.getCustomMeal() != null) {
            dto.setCustomMealId(log.getCustomMeal().getId());
            dto.setFoodName(log.getCustomMeal().getName());
        }

        return dto;
    }
}
