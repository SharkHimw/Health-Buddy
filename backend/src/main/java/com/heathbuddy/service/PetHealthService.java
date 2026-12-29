package com.heathbuddy.service;

import com.heathbuddy.model.PetHealth;
import com.heathbuddy.model.PetHealth.*;
import com.heathbuddy.model.TaskPlan;
import com.heathbuddy.repository.PetHealthRepository;
import com.heathbuddy.repository.PetHealthRepository.Day;
import com.heathbuddy.repository.PlanRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.*;
import java.util.*;
import static com.heathbuddy.model.PetGrowth.ZONE;

@Service
public class PetHealthService {
    public record Action(String kind, String value, String id, List<Span> meals, List<Span> sleepWindows) {}
    private final PetHealthRepository repo;
    private final PlanRepository plans;

    public PetHealthService(PetHealthRepository repo, PlanRepository plans) {
        this.repo = repo;
        this.plans = plans;
    }

    public List<StatusDay> history(String user) {
        return repo.history(user);
    }

    @Transactional
    public Report update(String user, Action action) {
        return settle(user, action, 0);
    }

    // 只允许库存事务调用，客户端不能通过通用照料接口自报饱食度。
    Report feedFromStock(String user, int gain) {
        return settle(user, null, gain);
    }

    private Report settle(String user, Action action, int gain) {
        String pet = repo.lockGoose(user);
        if (pet == null) {
            if (action != null) throw new IllegalArgumentException("当前没有可照料的小鹅");
            return null;
        }
        var now = LocalDateTime.now(ZONE);
        var today = now.toLocalDate();
        int minute = now.toLocalTime().toSecondOfDay() / 60;
        var previous = repo.latest(pet).orElse(null);
        Day day = previous;
        if (previous == null || previous.date().isBefore(today)) {
            Baseline base = Baseline.initial();
            if (previous != null) {
                var last = PetHealth.evaluate(previous.baseline(), previous.care(), repo.facts(user, previous.date()), 1439);
                base = previous.baseline().tomorrow(last);
                // 离线空白日不补扣分，也不累计连续天数。
                if (previous.date().plusDays(1).isBefore(today))
                    base = new Baseline(base.score(), base.status(), 0, 60, false);
            }
            day = new Day(today, base, new Care());
        }
        Care care = day.care();
        if (action != null && "schedule".equals(action.kind())) {
            care.manual = checked(action.meals());
            care.sleepWindows = checked(action.sleepWindows());
        }
        applyPlans(care, plans.findAll(user), today);
        var facts = repo.facts(user, today);
        if (action != null && !"schedule".equals(action.kind()))
            act(care, action, PetHealth.evaluate(day.baseline(),care,facts,minute), minute);
        if (gain > 0) care.paidMeals.add(new PaidMeal(minute, gain));
        var report = PetHealth.evaluate(day.baseline(),care,facts,minute);
        repo.save(pet, user, day, report);
        return report;
    }

    private static List<Span> checked(List<Span> slots) {
        if (slots == null || slots.size() > 96 || slots.stream().anyMatch(s ->
                s == null || s.start() < 0 || s.start() >= s.end() || s.end() > 1440))
            throw new IllegalArgumentException("请检查时间表时段");
        return PetHealth.merge(slots);
    }

    static void act(Care care, Action action, Report before, int minute) {
        String value = Objects.toString(action.value(),"");
        switch (Objects.toString(action.kind(),"")) {
            case "sleep" -> {
                if (!Set.of("good","fair","poor","").contains(value)) throw new IllegalArgumentException("请选择睡眠感受");
                care.sleep = value;
            }
            case "skip", "undo" -> {
                var slot = before.windows().stream().filter(w -> String.valueOf(w.start()).equals(value)
                        && !w.eaten() && w.end() <= minute).findFirst()
                        .orElseThrow(() -> new IllegalArgumentException("只能标记已结束且未记录的餐次"));
                if ("skip".equals(action.kind())) care.skipped.add(slot.start());
                else care.skipped.remove(slot.start());
            }
            case "skipWorkout" -> care.skipWorkout = "yes".equals(value);
            case "pat" -> {
                if (care.pats < 4 && (care.pettedAt < 0 || minute - care.pettedAt >= 30)) {
                    care.pats++;
                    care.pettedAt = minute;
                }
            }
            case "feed" -> {
                if (action.id() == null || !action.id().matches("[a-zA-Z0-9_-]{1,80}") || !PetHealth.FOOD.containsKey(value))
                    throw new IllegalArgumentException("请选择小食");
                if (care.snacks.stream().anyMatch(s -> s.id().equals(action.id()))) return;
                if (before.fullness() >= 100) throw new IllegalArgumentException("已经吃撑啦，等一会儿再吃吧。");
                if (before.stock().get(value) < 1) throw new IllegalArgumentException("今天的小食已经吃完啦");
                care.snacks.add(new Snack(action.id(), value, minute));
            }
            default -> throw new IllegalArgumentException("无法识别这次照料操作");
        }
    }

    static void applyPlans(Care care, List<TaskPlan> plans, LocalDate today) {
        var meals = new ArrayList<>(care.manual);
        var targets = new ArrayList<Target>();
        for (var plan : plans) {
            if (today.isBefore(PlanRules.start(plan)) || today.isAfter(PlanRules.end(plan))) continue;
            var d = plan.details();
            if (d.tasks() != null) {
                for (var task : d.tasks()) {
                    if (task.weekdays().contains(today.getDayOfWeek().getValue()))
                        add(meals, targets, task.type(), task.total(), task.metric(), task.mealWindows());
                }
            } else if ("day".equals(plan.period()) || "meal".equals(d.type())) {
                add(meals, targets, d.type(), d.total(), d.metric(), d.mealWindows());
            }
        }
        care.windows = PetHealth.merge(meals);
        care.targets = targets;
        care.skipped.removeIf(start -> care.windows.stream().noneMatch(w -> w.start() == start));
    }

    private static void add(List<Span> meals, List<Target> targets, String type, double total,
                            String metric, List<TaskPlan.Window> windows) {
        if ("meal".equals(type) && windows != null) {
            for (var w : windows) meals.add(new Span(LocalTime.parse(w.start()).toSecondOfDay()/60,
                    LocalTime.parse(w.end()).toSecondOfDay()/60));
        } else if (Set.of("exercise","walk","run").contains(type)) {
            targets.add(new Target(type, "distance".equals(metric), total));
        }
    }
}
