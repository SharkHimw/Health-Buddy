package com.heathbuddy.model;

import java.time.Instant;

/** 距离、热量和步数均为可选测量值。 */
public record WorkoutRequest(String id, String type, Instant startedAt, Instant at,
                             Double elapsedSeconds, Double distanceKm, Double estimatedCalories, Double steps,
                             WorkoutRoute route) {
    public WorkoutRequest(String id, String type, Instant startedAt, Instant at,
                          Double elapsedSeconds, Double distanceKm, Double estimatedCalories) {
        this(id, type, startedAt, at, elapsedSeconds, distanceKm, estimatedCalories, null, null);
    }
}
