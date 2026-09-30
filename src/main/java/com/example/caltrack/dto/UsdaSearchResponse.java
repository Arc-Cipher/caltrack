package com.example.caltrack.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record UsdaSearchResponse(
        @JsonProperty("foods") List<UsdaFoodItem> foods
) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record UsdaFoodItem(
            @JsonProperty("fdcId") Long fdcId,
            @JsonProperty("description") String description,
            @JsonProperty("foodNutrients") List<FoodNutrient> foodNutrients
    ) {
        public double getNutrientValue(String targetName) {
            if (foodNutrients == null) return 0.0;
            return foodNutrients.stream()
                    .filter(n -> n.matchesName(targetName))
                    .mapToDouble(FoodNutrient::getActualValue)
                    .findFirst()
                    .orElse(0.0);
        }

        public double getCalories() { return getNutrientValue("Energy"); }
        public double getProtein() { return getNutrientValue("Protein"); }
        public double getCarbs() { return getNutrientValue("Carbohydrate, by difference"); }
        public double getFat() { return getNutrientValue("Total lipid (fat)"); }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record FoodNutrient(
            @JsonProperty("nutrientName") String nutrientName, // Used in /search
            @JsonProperty("value") Double value,               // Used in /search
            @JsonProperty("amount") Double amount,             // Used in /foods?fdcIds=
            @JsonProperty("nutrient") NutrientDetail nutrient   // Used in /foods?fdcIds=
    ) {
        public boolean matchesName(String targetName) {
            String resolvedName = nutrientName != null ? nutrientName
                    : (nutrient != null ? nutrient.name() : "");
            if (resolvedName == null) return false;
            return resolvedName.equalsIgnoreCase(targetName)
                    || (targetName.equalsIgnoreCase("Energy") && resolvedName.toLowerCase().contains("energy"));
        }

        public double getActualValue() {
            if (value != null) return value;
            if (amount != null) return amount;
            return 0.0;
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record NutrientDetail(
            @JsonProperty("name") String name
    ) {}
}