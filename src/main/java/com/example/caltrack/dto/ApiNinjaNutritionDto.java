package com.example.caltrack.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonIgnoreProperties(ignoreUnknown = true)
public record ApiNinjaNutritionDto(
        String name,
        Double calories,
        @JsonProperty("serving_size_g") Double servingSizeG
) {}