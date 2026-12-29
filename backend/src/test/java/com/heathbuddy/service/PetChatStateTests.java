package com.heathbuddy.service;

import com.heathbuddy.model.PetProfile;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class PetChatStateTests {
    private String state(int mood, int fullness, int points) {
        return PetChatState.describe(new PetProfile("id", "CAT", "test", points / 50 + 1,
                points, fullness, mood), null, 0);
    }

    @Test
    void matchesMoodAndFullnessLabelsOnThePetPanel() {
        Map.of(0, "难过", 24, "难过", 25, "低落", 44, "低落", 45, "平静", 64, "平静",
                65, "开心", 84, "开心", 85, "非常开心", 100, "非常开心").forEach((n, label) ->
                assertTrue(state(n, 60, 0).contains("心情 " + n + "/100（" + label + "）")));
        Map.of(0, "非常饿", 19, "非常饿", 20, "有点饿", 39, "有点饿", 40, "很舒服", 79, "很舒服",
                80, "吃饱了", 89, "吃饱了", 90, "吃撑了", 100, "吃撑了").forEach((n, label) ->
                assertTrue(state(75, n, 0).contains("饱食度 " + n + "%（" + label + "）")));
    }

    @Test
    void distinguishesLevelsFromLifeStagesAndHandlesMissingData() {
        assertTrue(state(60, 60, 149).contains("距青年期还差 1 点"));
        assertTrue(state(60, 60, 150).contains("Lv.4（青年期），累计 150 点，距下一级还差 50 点，阶段进度 0%，距成年期还差 450 点"));
        assertTrue(state(60, 60, 599).contains("距成年期还差 1 点"));
        assertTrue(state(60, 60, 600).contains("Lv.13（成年期），累计 600 点，距下一级还差 50 点，本级进度 0%"));
        assertTrue(state(60, 60, 625).contains("本级进度 50%"));
        assertTrue(PetChatState.describe(null, null, 0).contains("不可用"));
    }
}
