package com.heathbuddy.model;

import java.time.Instant;

// 仅供服务端内部使用，绝不能作为接口响应返回。
public record UserAccount(String id, String username, String passwordHash, String nickname,
                   String avatarUrl, String status, Instant createdAt) {
    public UserProfile profile(PetProfile pet) {
        return new UserProfile(id, username, nickname, avatarUrl, status, createdAt, pet);
    }
}
