package com.heathbuddy.service;

import com.heathbuddy.model.PetHealth;
import com.heathbuddy.model.PetProfile;

import static com.heathbuddy.model.PetGrowth.*;

/** 只选取宠物面板上的游戏数值。不要序列化账号、整个健康报告或用户的生活记录。 */
final class PetChatState {
    private PetChatState() {}

    static String describe(PetProfile pet, PetHealth.Report report, int feedingBonus) {
        if (pet == null) return "未绑定宠物，当前状态不可用。";
        int mood = report == null ? pet.mood() : report.mood();
        // 猫、兔的当日喂食只保存在本机。小鹅的报告已经计算喂食，不能叠加。
        int fullness = report == null ? pet.fullness() : report.fullness();
        if ("CAT".equals(pet.species()) || "RABBIT".equals(pet.species())) {
            fullness = Math.min(100, fullness + feedingBonus);
        }
        String moodLabel = mood >= 85 ? "非常开心" : mood >= 65 ? "开心" : mood >= 45 ? "平静" : mood >= 25 ? "低落" : "难过";
        String satiety = fullness >= 90 ? "吃撑了" : fullness >= 80 ? "吃饱了" : fullness >= 40 ? "很舒服"
                : fullness >= 20 ? "有点饿" : "非常饿";
        String state = "心情 " + mood + "/100（" + moodLabel + "），饱食度 " + fullness + "%（" + satiety + "）。\n"
                + growth(pet) + "\n";
        if (report == null) return state + "没有可用的宠物健康值和健康状态。";
        String status = switch (report.status()) {
            case "healthy" -> "健康";
            case "recovering" -> "恢复中";
            case "sick" -> "生病，今天暂停成长";
            default -> "状态未知";
        };
        return state + "健康值 " + report.health() + "/100（" + status + "），今日健康值变化 "
                + report.change() + " 分。";
    }

    // 和首页 growthProgress 一致，成年前显示阶段进度，成年后显示本级进度。
    private static String growth(PetProfile pet) {
        long total = pet.growth();
        boolean baby = total < YOUTH_POINTS;
        boolean adult = total >= ADULT_POINTS;
        String stage = baby ? "幼年期" : adult ? "成年期" : "青年期";
        long toLevel = LEVEL_POINTS - total % LEVEL_POINTS;
        long start = baby ? 0 : YOUTH_POINTS;
        long goal = baby ? YOUTH_POINTS : ADULT_POINTS;
        String progress = adult ? "本级进度 " + (total % LEVEL_POINTS * 100 / LEVEL_POINTS) + "%"
                : "阶段进度 " + ((total - start) * 100 / (goal - start)) + "%，距"
                + (baby ? "青年期" : "成年期") + "还差 " + (goal - total) + " 点";
        return "成长等级 Lv." + pet.level() + "（" + stage + "），累计 " + total + " 点，距下一级还差 "
                + toLevel + " 点，" + progress + "。";
    }
}
