package com.heathbuddy.service;

import com.heathbuddy.model.TaskPlan;
import com.heathbuddy.model.TaskPlan.Arrangement;
import com.heathbuddy.model.TaskPlan.Window;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** 校验计划日期、任务目标和每日用餐时段。 */
final class PlanRules {
    private static final Set<String> WORKOUT_TYPES = Set.of("exercise", "run", "walk");
    private static final Set<String> TYPES = Set.of("exercise", "run", "walk", "meal", "general");

    private PlanRules() {}

    static void validate(TaskPlan plan, boolean legacy) {
        validateId(plan.id());
        validateTitle(plan.title());
        var details = plan.details();
        if (details == null || plan.period() == null) throw new IllegalArgumentException("请填写计划内容");
        switch (plan.period()) {
            case "week" -> {
                requireDate(plan.periodKey());
                if (plan.periodKey().getDayOfWeek() != DayOfWeek.MONDAY) {
                    throw new IllegalArgumentException("周计划必须从周一开始");
                }
                if (details.tasks() == null && legacy) {
                    validateFields(details.type(), details.total(), details.metric(), details.mealWindows(), true);
                    validateCount(details.checkIns(), details.total());
                } else {
                    validateSchedule(plan.periodKey(), details.tasks(), legacy);
                }
            }
            case "day", "stage" -> {
                requireDate(start(plan));
                requireDate(end(plan));
                if (end(plan).isBefore(start(plan)) || details.tasks() != null) {
                    throw new IllegalArgumentException("计划日期或内容不正确");
                }
                boolean cumulative = "stage".equals(plan.period());
                validateFields(details.type(), details.total(), details.metric(), details.mealWindows(), legacy || cumulative);
                validateCount(details.checkIns(), details.total());
            }
            default -> throw new IllegalArgumentException("不支持这个计划类型");
        }
    }

    private static void validateSchedule(LocalDate monday, List<Arrangement> tasks, boolean importing) {
        if (tasks == null || tasks.isEmpty() || tasks.size() > 50) {
            throw new IllegalArgumentException("周计划需要 1 至 50 项安排");
        }
        var ids = new HashSet<String>();
        for (var task : tasks) {
            if (task == null) throw new IllegalArgumentException("请填写安排内容");
            validateId(task.id());
            validateTitle(task.title());
            validateFields(task.type(), task.total(), task.metric(), task.mealWindows(), importing);
            var days = task.weekdays();
            if (!ids.add(task.id()) || days == null || days.isEmpty() || days.size() > 7 ||
                    days.stream().anyMatch(day -> day == null || day < 1 || day > 7) ||
                    new HashSet<>(days).size() != days.size()) {
                throw new IllegalArgumentException("请为每项安排选择有效的星期");
            }
            if (task.checkIns() == null) continue;
            for (var checkIn : task.checkIns().entrySet()) {
                if (checkIn.getKey().isBefore(monday) || checkIn.getKey().isAfter(monday.plusDays(6)) ||
                        !days.contains(checkIn.getKey().getDayOfWeek().getValue())) {
                    throw new IllegalArgumentException("打卡日期与安排不一致");
                }
                validateCount(checkIn.getValue(), task.total());
            }
        }
    }

    private static void validateFields(String type, Double total, String metric, List<Window> windows, boolean importing) {
        if (type == null || !TYPES.contains(type) || total == null || !Double.isFinite(total) ||
                total < 0.01 || total > 9999) {
            throw new IllegalArgumentException("请填写有效的任务类型和目标");
        }
        boolean distance = "distance".equals(metric) && WORKOUT_TYPES.contains(type);
        if (!distance && total != Math.rint(total)) throw new IllegalArgumentException("目标数量须为整数");
        var slots = windows == null ? List.<Window>of() : windows;
        if (!"meal".equals(type) && !slots.isEmpty()) throw new IllegalArgumentException("只有饮食计划可设置用餐时段");
        if ("meal".equals(type) && !importing && (total > 24 || slots.size() != total.intValue())) {
            throw new IllegalArgumentException("请为每一餐设置一个用餐时段，最多 24 餐");
        }
        if (slots.size() > 24 || slots.stream().anyMatch(window -> window == null || !isTime(window.start()) ||
                !isTime(window.end()) || window.start().compareTo(window.end()) >= 0)) {
            throw new IllegalArgumentException("用餐结束时间须晚于开始时间");
        }
        String lastEnd = "";
        for (var slot : slots.stream().sorted(Comparator.comparing(Window::start)).toList()) {
            if (lastEnd.compareTo(slot.start()) > 0) throw new IllegalArgumentException("用餐时段不能重叠");
            lastEnd = slot.end();
        }
    }

    private static boolean isTime(String time) {
        return time != null && time.matches("(?:[01][0-9]|2[0-3]):[0-5][0-9]");
    }

    private static void validateCount(Integer count, double total) {
        if (count != null && (count < 0 || count > total)) throw new IllegalArgumentException("打卡次数超出目标");
    }

    private static void requireDate(LocalDate date) {
        if (date == null || date.getYear() < 1000 || date.getYear() > 9998) {
            throw new IllegalArgumentException("请填写有效的计划日期");
        }
    }

    private static void validateTitle(String title) {
        if (title == null || title.isBlank() || title.codePointCount(0, title.length()) > 32) {
            throw new IllegalArgumentException("名称需为 1 至 32 个字");
        }
    }

    static void validateId(String id) {
        if (id == null || !id.matches("[a-zA-Z0-9_-]{1,80}")) throw new IllegalArgumentException("计划编号不正确");
    }

    static LocalDate start(TaskPlan plan) {
        return "stage".equals(plan.period()) ? plan.startDate() : plan.periodKey();
    }

    static LocalDate end(TaskPlan plan) {
        if ("stage".equals(plan.period())) return plan.endDate();
        if ("week".equals(plan.period())) return plan.periodKey().plusDays(6);
        return plan.periodKey();
    }
}
