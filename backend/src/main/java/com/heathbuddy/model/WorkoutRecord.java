package com.heathbuddy.model;

import com.fasterxml.jackson.annotation.JsonFormat;

import java.time.Instant;

public record WorkoutRecord(String id, String type, String label,
                            @JsonFormat(shape = JsonFormat.Shape.STRING) Instant startedAt,
                            @JsonFormat(shape = JsonFormat.Shape.STRING) Instant at,
                            int elapsedSeconds, Double distanceKm, Double estimatedCalories,
                            @JsonFormat(shape = JsonFormat.Shape.STRING) Instant receivedAt,
                            PetGrowth.Award growth, Integer steps, boolean hasRoute) {
    public WorkoutRecord(String id, String type, String label, Instant startedAt, Instant at,
                         int elapsedSeconds, Double distanceKm, Double estimatedCalories, Instant receivedAt) {
        this(id, type, label, startedAt, at, elapsedSeconds, distanceKm, estimatedCalories, receivedAt, null, null, false);
    }

    public WorkoutRecord withGrowth(PetGrowth.Award award) {
        return new WorkoutRecord(id, type, label, startedAt, at, elapsedSeconds,
                distanceKm, estimatedCalories, receivedAt, award, steps, hasRoute);
    }
}
