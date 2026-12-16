package com.heathbuddy.model;

import com.fasterxml.jackson.annotation.JsonFormat;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/** 单日任务、周计划或阶段目标。 */
public record TaskPlan(String id, String title, String period,
                       @JsonFormat(shape = JsonFormat.Shape.STRING) LocalDate periodKey,
                       @JsonFormat(shape = JsonFormat.Shape.STRING) LocalDate startDate,
                       @JsonFormat(shape = JsonFormat.Shape.STRING) LocalDate endDate,
                       Details details, Integer revision) {
    public record Window(String start, String end) {}

    public record Arrangement(String id, String title, String type, Double total, String metric,
                              List<Window> mealWindows, List<Integer> weekdays, Map<LocalDate, Integer> checkIns) {}

    public record Details(String type, Double total, String metric, List<Window> mealWindows,
                          Integer checkIns, List<Arrangement> tasks) {}
}
