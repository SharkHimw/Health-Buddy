package com.heathbuddy.model;

import java.time.Instant;

public record UserProfile(String id, String username, String nickname,
                          String avatarUrl, String status, Instant createdAt, PetProfile pet) {
}
