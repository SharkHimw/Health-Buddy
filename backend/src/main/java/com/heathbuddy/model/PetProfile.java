package com.heathbuddy.model;

public record PetProfile(String id, String species, String name, int level,
                         long growth, int fullness, int mood) {
}
