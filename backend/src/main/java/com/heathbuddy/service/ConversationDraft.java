package com.heathbuddy.service;

import com.heathbuddy.model.TaskPlan;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** 把不可信的模型字段转换成无主键的草稿，再用正式计划规则检查。 */
record ConversationDraft(ObjectMapper json, LocalDate today, LocalDate monday) {
    private static final Set<String> TASK = Set.of("title", "type", "metric", "total", "weekdays", "mealWindows");
    private static final Set<String> STAGE = Set.of("period", "title", "type", "metric", "total", "startDate", "endDate", "durationDays");
    private static final Set<String> ACTIVITY = Set.of("walk", "run", "exercise");

    private static void require(boolean valid, String message) {
        if (!valid) throw new IllegalArgumentException(message);
    }

    private static void fields(JsonNode node, Set<String> names) {
        require(node != null && node.isObject() && names.containsAll(node.propertyNames()), "请检查计划字段。");
    }

    private static List<JsonNode> list(JsonNode node, int limit) {
        if (node.isMissingNode()) return List.of();
        require(node.isArray() && node.size() <= limit, "安排数量或列表格式不正确。");
        return List.copyOf(node.values());
    }

    private static int number(JsonNode value, int max) {
        require(value.isIntegralNumber() && value.canConvertToInt() && value.intValue() > 0 && value.intValue() <= max,
                "请检查星期、序号或天数。");
        return value.intValue();
    }

    private static String title(JsonNode task) {
        var name = task.path("title");
        require(name.isString() && name.asString().chars().noneMatch(Character::isISOControl), "请检查任务名称。");
        return name.asString().strip();
    }

    private LocalDate date(JsonNode field) {
        try {
            LocalDate value = switch (field.asString("")) {
                case "today" -> today;
                case "tomorrow" -> today.plusDays(1);
                case "this" -> monday;
                case "next" -> monday.plusWeeks(1);
                default -> LocalDate.parse(field.asString(""));
            };
            require(value.getYear() >= 1000 && value.getYear() <= 9998, "请指定有效的计划日期。");
            return value;
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("请指定有效的计划日期。");
        }
    }

    private TaskPlan.Arrangement task(JsonNode node, int index, boolean week) {
        if (week) fields(node, TASK);
        String type = node.path("type").asString("");
        var amount = node.path("total");
        require(amount.isNumber() && Double.isFinite(amount.asDouble()), "请检查目标数值。");
        double total = amount.asDouble();
        String metric = node.path("metric").asString("minutes");
        if (ACTIVITY.contains(type)) {
            require(!node.has("metric") || node.path("metric").isString(), "请检查运动目标单位。");
        } else metric = "minutes";
        require(metric.equals("minutes") || metric.equals("distance") && Math.abs(total * 100 - Math.rint(total * 100)) < 1e-7,
                "请检查运动目标单位和精度。");
        var days = list(node.path("weekdays"), 7).stream().map(d -> number(d, 7)).sorted().toList();
        var windows = new ArrayList<TaskPlan.Window>();
        for (var slot : list(node.path("mealWindows"), 24)) {
            fields(slot, Set.of("start", "end"));
            windows.add(new TaskPlan.Window(slot.path("start").asString(""), slot.path("end").asString("")));
        }
        windows.sort(java.util.Comparator.comparing(TaskPlan.Window::start));
        return new TaskPlan.Arrangement("draft-" + index, title(node), type, total, metric, windows, days, null);
    }

    private ObjectNode clean(TaskPlan.Arrangement task, boolean week) {
        var result = json.createObjectNode().put("title", task.title()).put("type", task.type())
                .put("total", task.total()).put("metric", task.metric());
        if (week) result.set("weekdays", json.valueToTree(task.weekdays()));
        if (!task.mealWindows().isEmpty()) result.set("mealWindows", json.valueToTree(task.mealWindows()));
        return result;
    }

    ObjectNode check(JsonNode raw, boolean proposal) {
        require(raw != null && raw.isObject(), "没有收到完整计划。");
        String period = raw.path("period").asString("");
        String title = title(raw);
        TaskPlan plan;
        ObjectNode result;
        if ("week".equals(period)) {
            fields(raw, Set.of("period", "title", "weekStart", "tasks"));
            var start = date(raw.path("weekStart"));
            if (proposal) require(start.equals(monday) || start.equals(monday.plusWeeks(1)), "请选择本周或下周。");
            result = json.createObjectNode().put("period", period).put("title", title).put("weekStart", start.toString());
            var items = result.putArray("tasks");
            var tasks = new ArrayList<TaskPlan.Arrangement>();
            var active = new HashSet<Integer>();
            for (var row : list(raw.path("tasks"), 50)) {
                var item = task(row, tasks.size(), true);
                if (proposal && ACTIVITY.contains(item.type())) {
                    require(!"minutes".equals(item.metric()) || item.total() <= 45, "单次运动请安排在 45 分钟内。");
                    for (int day : item.weekdays()) require(active.add(day) && active.size() <= 5, "同日只安排一项运动，每周最多安排五个运动日。");
                }
                tasks.add(item);
                items.add(clean(item, true));
            }
            plan = new TaskPlan("draft", title, period, start, null, null,
                    new TaskPlan.Details(null, null, null, null, null, tasks), null);
        } else {
            require("stage".equals(period), "请选择周计划或阶段目标。");
            fields(raw, STAGE);
            var start = date(raw.path("startDate"));
            require(raw.has("durationDays") != raw.has("endDate"), "请指定阶段结束日期或天数。");
            var end = raw.has("durationDays") ? start.plusDays(number(raw.path("durationDays"), 84) - 1) : date(raw.path("endDate"));
            if (proposal) require(!end.isBefore(today) && end.toEpochDay() - start.toEpochDay() < 84, "请选择尚未结束的 1 至 84 天。");
            var item = task(raw, 0, false);
            result = clean(item, false).put("period", period).put("startDate", start.toString()).put("endDate", end.toString());
            plan = new TaskPlan("draft", title, period, null, start, end,
                    new TaskPlan.Details(item.type(), item.total(), item.metric(), List.of(), null, null), null);
        }
        PlanRules.validate(plan, false);
        return result;
    }

    private static void merge(ObjectNode target, JsonNode patch, Set<String> allowed) {
        fields(patch, allowed);
        for (String name : patch.propertyNames()) target.set(name, patch.path(name));
    }

    ObjectNode edit(ObjectNode current, JsonNode changes) {
        require(current != null && changes.isObject() && !changes.isEmpty(), "请先生成一份草稿。");
        var next = current.deepCopy();
        if (!current.has("tasks")) {
            var allowed = new HashSet<>(STAGE);
            allowed.remove("period");
            if (changes.has("durationDays")) next.remove("endDate");
            merge(next, changes, allowed);
        } else {
            fields(changes, Set.of("title", "weekStart", "updates", "remove", "add"));
            for (String field : List.of("title", "weekStart")) if (changes.has(field)) next.set(field, changes.path(field));
            var rows = next.withArray("tasks");
            var changed = new HashSet<Integer>();
            for (var update : list(changes.path("updates"), 50)) {
                int index = number(update.path("index"), rows.size()) - 1;
                require(changed.add(index), "同一项安排请合并修改。");
                ObjectNode values = (ObjectNode) update.deepCopy();
                values.remove("index");
                var row = (ObjectNode) rows.get(index);
                if (values.has("type") && !"meal".equals(values.path("type").asString(""))) row.remove("mealWindows");
                merge(row, values, TASK);
            }
            var remove = new ArrayList<Integer>();
            for (var value : list(changes.path("remove"), 50)) {
                int index = number(value, rows.size()) - 1;
                require(changed.add(index), "不能同时修改和删除同一项。");
                remove.add(index);
            }
            remove.sort(java.util.Comparator.reverseOrder());
            for (int index : remove) rows.remove(index);
            for (var addition : list(changes.path("add"), 50)) rows.add(addition);
        }
        return check(next, true);
    }
}
