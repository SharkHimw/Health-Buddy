package com.heathbuddy.model;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

/** 每日合计是成长日记的来源，删除或补录后按时间顺序重建里程碑。 */
public record PetGrowth(String adopted, String today, long total, int level, String stage,
                        String youthAt, String adultAt, List<Day> days) {
    public static final ZoneOffset ZONE = ZoneOffset.ofHours(8);
    public static final int LEVEL_POINTS = 50;
    public static final int YOUTH_POINTS = 150;
    public static final int ADULT_POINTS = 600;
    public record Day(String date, long seconds, int activity, int bonus) {
        public static Day of(String date, long seconds) {
            long minutes = seconds / 60;
            return new Day(date, seconds, (int) Math.min(20, minutes), minutes >= 5 ? 10 : 0);
        }
    }
    public record Award(long total, int level, String stage, String previousStage,
                        int activity, int bonus, int dayPoints, boolean paused) {}

    public static PetGrowth from(String adopted, List<Day> days) {
        long total = 0;
        String youth = null, adult = null;
        for (Day day : days) {
            total += day.activity() + day.bonus();
            if (total >= YOUTH_POINTS && youth == null) youth = day.date();
            if (total >= ADULT_POINTS && adult == null) adult = day.date();
        }
        String stage = adult != null ? "adult" : youth != null ? "youth" : "baby";
        return new PetGrowth(adopted, LocalDate.now(ZONE).toString(), total, (int)(total / LEVEL_POINTS + 1),
                stage, youth, adult, days);
    }

    private Day day(String date) {
        return days.stream().filter(d -> d.date().equals(date)).findFirst().orElse(Day.of(date, 0));
    }

    public Award changeSince(PetGrowth before, String date) {
        return changeSince(before, date, false);
    }

    public Award changeSince(PetGrowth before, String date, boolean paused) {
        Day last = before.day(date), next = day(date);
        return new Award(total, level, stage, before.stage(), next.activity() - last.activity(),
                next.bonus() - last.bonus(), next.activity() + next.bonus(), paused);
    }
}
