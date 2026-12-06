package com.example.caltrack.services;

import com.example.caltrack.dto.*;
import com.example.caltrack.entity.CustomMealsEntity;
import com.example.caltrack.entity.FoodItemEntity;
import com.example.caltrack.entity.FoodLogEntity;
import com.example.caltrack.entity.UserEntity;
import com.example.caltrack.exception.ExternalServiceException;
import com.example.caltrack.exception.ResourceNotFoundException;
import com.example.caltrack.exception.UnauthorizedAccessException;
import com.example.caltrack.exception.UserNotFoundException;
import com.example.caltrack.repository.CustomMealRepository;
import com.example.caltrack.repository.FoodItemRepository;
import com.example.caltrack.repository.FoodlogRepository;
import com.example.caltrack.repository.UserRepository;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import lombok.extern.slf4j.Slf4j;
import java.net.http.HttpClient;
import java.time.Duration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClientException;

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
@Slf4j
@RequiredArgsConstructor
@Service
public class FoodlogService {

    private static final double USDA_BASE_SERVING_GRAMS = 100.0;

    private final FoodlogRepository foodlogRepository;
    private final FoodItemRepository foodItemRepository;
    private final UserRepository userRepository;
    private final CustomMealRepository customMealRepository;
    private final CacheManager cacheManager;
    private final ProfileService profileService;
    private final DailyTotalsService dailyTotalsService;

    @Value("${usda.api.key}")
    private String apiKey;

    @Value("${usda.api.url}")
    private String apiUrl;

    private final RestClient restClient = buildRestClient();

    private static RestClient buildRestClient() {
        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(3))
                .build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(httpClient);
        factory.setReadTimeout(Duration.ofSeconds(5));
        return RestClient.builder().requestFactory(factory).build();
    }

    private UsdaSearchResponse callUsda(String uriTemplate, Object... uriVariables) {
        try {
            return restClient.get()
                    .uri(uriTemplate, uriVariables)
                    .retrieve()
                    .body(UsdaSearchResponse.class);
        } catch (RestClientException e) {
            // Log only the exception type: connection errors include the full URL, and that contains your API key
            log.warn("USDA request failed: {}", e.getClass().getSimpleName());
            throw new ExternalServiceException("The food database is temporarily unavailable. Please try again shortly.");
        }
    }

    // ------------------------------------------------------------------
    // Daily summary
    // ------------------------------------------------------------------

    public DailySummaryDto getDailySummary(String username, LocalDate date) {
        Integer target = profileService.getProfile(username).getTargetCalories();
        int targetCalories = (target != null) ? target : 0;

        DailyTotalsDto totals = dailyTotalsService.getTotals(username, date);

        double remainingCalories = targetCalories - totals.getConsumedCalories();

        return DailySummaryDto.builder()
                .date(date)
                .targetCalories(targetCalories)
                .consumedCalories(roundToOneDecimal(totals.getConsumedCalories()))
                .remainingCalories(roundToOneDecimal(remainingCalories))
                .totalProteinGrams(roundToOneDecimal(totals.getTotalProteinGrams()))
                .totalCarbsGrams(roundToOneDecimal(totals.getTotalCarbsGrams()))
                .totalFatGrams(roundToOneDecimal(totals.getTotalFatGrams()))
                .build();
    }


    private double roundToOneDecimal(double value) {
        return Math.round(value * 10.0) / 10.0;
    }

    // ------------------------------------------------------------------
    // Create food log (catalog OR custom meal)
    // ------------------------------------------------------------------

    @CacheEvict(value = "dailyTotals", key = "#username + ':' + T(java.time.LocalDate).now()")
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
        UsdaSearchResponse response = callUsda(
                apiUrl + "?query={query}&pageSize=10&api_key={apiKey}", fdcId.toString(), apiKey);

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
        UsdaSearchResponse response = callUsda(
                apiUrl + "?query={query}&pageSize=1&api_key={apiKey}", query, apiKey);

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

    @Transactional
    public foodlogresponsedto deleteuserlog(String username, Long id) {
        FoodLogEntity log = foodlogRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Food log not found with ID: " + id));

        if (!log.getUser().getUsername().equalsIgnoreCase(username)) {
            throw new UnauthorizedAccessException("Unauthorized: User " + username + " does not own log ID " + id);
        }

        foodlogresponsedto dto = mapToDto(log);
        foodlogRepository.delete(log);
        Cache summaryCache = cacheManager.getCache("dailyTotals");
        if (summaryCache != null) {
            summaryCache.evict(username + ":" + log.getDateTime().toLocalDate());
        }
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

        UsdaSearchResponse response = callUsda(
                apiUrl + "?query={query}&pageSize=10&api_key={apiKey}", query, apiKey);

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