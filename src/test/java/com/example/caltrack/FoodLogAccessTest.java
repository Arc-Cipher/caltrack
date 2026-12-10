package com.example.caltrack;

import com.example.caltrack.support.AbstractIntegrationTest;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class FoodLogAccessTest extends AbstractIntegrationTest {

    @Test
    void userCannotSeeOrDeleteSomeoneElsesFoodLog() throws Exception {
        String tokenA = registerAndLogin(newUsername());
        String tokenB = registerAndLogin(newUsername());
        int logId = createLogFromCustomMeal(tokenA, createCustomMeal(tokenA));

        // B gets "not found", the same answer as for a log that does not exist at all
        mockMvc.perform(delete("/api/v1/food-logs/" + logId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenB)))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/v1/food-logs/999999")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenB)))
                .andExpect(status().isNotFound());

        // B's own list is empty, A still has the log
        mockMvc.perform(get("/api/v1/food-logs").header(HttpHeaders.AUTHORIZATION, bearer(tokenB)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
        mockMvc.perform(get("/api/v1/food-logs").header(HttpHeaders.AUTHORIZATION, bearer(tokenA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(logId));

        // The owner can delete it
        mockMvc.perform(delete("/api/v1/food-logs/" + logId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenA)))
                .andExpect(status().isOk());
    }

    @Test
    void userCannotReadSomeoneElsesCustomMeal() throws Exception {
        String tokenA = registerAndLogin(newUsername());
        String tokenB = registerAndLogin(newUsername());
        int mealId = createCustomMeal(tokenA);

        mockMvc.perform(get("/api/v1/custom-meals/" + mealId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenB)))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/custom-meals/" + mealId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenA)))
                .andExpect(status().isOk());
    }

    @Test
    void dailySummaryIsPerUserAndUpdatesWhenALogIsAdded() throws Exception {
        String tokenA = registerAndLogin(newUsername());
        String tokenB = registerAndLogin(newUsername());

        // First call fills the cache with zeros
        mockMvc.perform(get("/api/v1/food-logs/summary").header(HttpHeaders.AUTHORIZATION, bearer(tokenA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.consumedCalories").value(0.0));

        // 100 g of a 100 kcal per 100 g meal = 100 kcal; adding the log must evict the cached zeros
        createLogFromCustomMeal(tokenA, createCustomMeal(tokenA));

        mockMvc.perform(get("/api/v1/food-logs/summary").header(HttpHeaders.AUTHORIZATION, bearer(tokenA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.consumedCalories").value(100.0));

        // The other user is unaffected
        mockMvc.perform(get("/api/v1/food-logs/summary").header(HttpHeaders.AUTHORIZATION, bearer(tokenB)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.consumedCalories").value(0.0));
    }

    // ---------------------------------------------------------------

    private int createCustomMeal(String token) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/custom-meals")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Test meal","calories":100,"protein100Grams":5,"carbs100Grams":10,"fat100Grams":2}
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        return JsonPath.read(result.getResponse().getContentAsString(), "$.id");
    }

    private int createLogFromCustomMeal(String token, int customMealId) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/food-logs")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"customMealId":%d,"amount":100,"mealType":"LUNCH"}
                                """.formatted(customMealId)))
                .andExpect(status().isCreated())
                .andReturn();
        return JsonPath.read(result.getResponse().getContentAsString(), "$.id");
    }
}