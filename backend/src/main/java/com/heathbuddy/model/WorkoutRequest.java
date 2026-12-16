package com.heathbuddy.model;

import java.time.Instant;

/** 接收前端 fetch 的 JSON 请求体；距离、热量允许尚未测量。 */
public record WorkoutRequest(String id, String type, Instant startedAt, Instant at,
                             Double elapsedSeconds, Double distanceKm, Double estimatedCalories) {
}
