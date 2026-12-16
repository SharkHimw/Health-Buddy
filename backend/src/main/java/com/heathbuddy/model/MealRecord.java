package com.heathbuddy.model;

import com.fasterxml.jackson.annotation.JsonFormat;

import java.time.Instant;
import java.util.List;

/** 饮食接口接收和返回的记录。 */
public record MealRecord(String id, @JsonFormat(shape = JsonFormat.Shape.STRING) Instant at,
                         List<Food> items, Double estimatedCalories, String source, boolean sharedWithPet) {
    public record Food(String name, String portion) {}
}
