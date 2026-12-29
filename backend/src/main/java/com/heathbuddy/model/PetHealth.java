package com.heathbuddy.model;

import java.util.*;

/** 小鹅的游戏数值。计划与记录分别保存，未记录的餐食或睡眠不视作跳过。 */
public final class PetHealth {
    public record StatusDay(String date, String status) {}

    private PetHealth() {}

    public record Span(int start, int end) {
        public boolean contains(int minute) { return start <= minute && minute < end; }
    }
    public record Target(String type, boolean distance, double total) {}
    public record Meal(int minute, boolean shared) {}
    public record Exercise(String type, int seconds, double km) {}
    public record PaidMeal(int minute, int gain) {}
    public record Snack(String id, String food, int minute) {}
    public record Window(int start, int end, boolean eaten, boolean skipped) {}
    public record Facts(List<Meal> meals, List<Exercise> workouts) {}

    public static final Map<String, Integer> FOOD = Map.of("oats", 6, "berries", 4, "pumpkin", 8);
    public static final Map<String, Integer> STOCK = Map.of("oats", 3, "berries", 3, "pumpkin", 2);

    public static final class Care {
        public List<Span> manual = List.of();
        public List<Span> sleepWindows = List.of();
        public List<Span> windows = List.of();
        public List<Target> targets = List.of();
        public List<PaidMeal> paidMeals = new ArrayList<>();
        public List<Snack> snacks = new ArrayList<>();
        public Set<Integer> skipped = new HashSet<>();
        public String sleep = "";
        public boolean skipWorkout;
        public int pettedAt = -1;
        public int pats;
    }

    public record Baseline(int score, String status, int streak, int fullness, boolean missedWorkout) {
        public static Baseline initial() { return new Baseline(85, "healthy", 0, 64, false); }

        // 只有换日才迁移状态，防止反复刷新或临界分数引发多次结算。
        public Baseline tomorrow(Report result) {
            int score = result.health();
            int count = 0;
            String next = status;
            switch (status) {
                case "healthy" -> {
                    if (score < 60) count = streak + 1;
                    if (count >= 2) next = "sick";
                }
                case "sick" -> {
                    if (score >= 65 && result.change() > 0) next = "recovering";
                }
                case "recovering" -> {
                    if (score < 60) next = "sick";
                    else if (score >= 80 && result.change() >= 0) count = streak + 1;
                    if (count >= 2) next = "healthy";
                }
            }
            return new Baseline(score, next, next.equals(status) ? count : 0,
                    Math.max(42, result.fullness()), result.skippedWorkout());
        }
    }

    public record Report(int health, String status, int fullness, int mood, String sleep,
                         List<Window> windows, int workoutMinutes, boolean plannedWorkout, boolean metWorkout,
                         boolean skippedWorkout, Map<String, Integer> stock, int change,
                         int sleepPoints, int foodPoints, int workoutPoints, boolean hungry, boolean overfull) {}

    public static List<Span> merge(Collection<Span> ranges) {
        var result = new ArrayList<Span>();
        for (var slot : ranges.stream().sorted(Comparator.comparingInt(Span::start)).toList()) {
            if (!result.isEmpty() && result.getLast().end() > slot.start()) {
                var prev = result.removeLast();
                result.add(new Span(prev.start(), Math.max(prev.end(), slot.end())));
            } else result.add(slot);
        }
        return result;
    }

    private static boolean met(Target target, List<Exercise> records) {
        return records.stream().filter(w -> "exercise".equals(target.type()) || target.type().equals(w.type()))
                .mapToDouble(w -> target.distance() ? w.km() : w.seconds() / 60.0).sum() + 1e-6 >= target.total();
    }

    private static boolean sleeping(Care care, int minute) {
        if (care.sleepWindows.isEmpty()) return minute < 360 || minute >= 1380;
        return care.sleepWindows.stream().anyMatch(w -> w.contains(minute));
    }

    // 以相邻两餐的间隔分摊消耗，非计划时段缓慢下降，睡眠时降低消耗。
    private static double loss(Care care, int minute) {
        if (sleeping(care, minute)) return 1.0 / 60;
        int previous = -1;
        for (var w : care.windows) {
            if (w.contains(minute)) return 4.0 / 60;
            if (w.start() > minute) {
                if (previous >= 0) return Math.clamp(34.0 / (w.start() - previous), 3.0 / 60, 10.0 / 60);
                break;
            }
            previous = w.end();
        }
        return 4.0 / 60;
    }

    public static Report evaluate(Baseline base, Care care, Facts facts, int minute) {
        var windows = new ArrayList<Window>();
        var gains = new int[1440];
        var occupied = new HashSet<Integer>();
        int shared = 0;
        int lastExtra = -60;
        for (var meal : facts.meals().stream().sorted(Comparator.comparingInt(Meal::minute)).toList()) {
            if (!meal.shared() || meal.minute() > minute) continue;
            var planned = care.windows.stream().filter(w -> w.contains(meal.minute())).findFirst();
            if (planned.isPresent()) {
                if (!occupied.add(planned.get().start())) continue;
            } else {
                if (meal.minute() - lastExtra < 60) continue;
                lastExtra = meal.minute();
            }
            gains[meal.minute()] += planned.isPresent() || care.windows.isEmpty() ? 34 : 12;
            shared++;
        }
        for (var w : care.windows) {
            boolean eaten = facts.meals().stream().anyMatch(m -> m.minute() <= minute && w.contains(m.minute()));
            windows.add(new Window(w.start(), w.end(), eaten, !eaten && care.skipped.contains(w.start())));
        }
        for (var meal : care.paidMeals) gains[meal.minute()] += meal.gain();
        var stock = new HashMap<>(STOCK);
        for (var s : care.snacks) {
            gains[s.minute()] += FOOD.get(s.food());
            stock.merge(s.food(), -1, Integer::sum);
        }
        double fullness = base.fullness();
        int low = 0, high = 0, comfort = 0;
        boolean hungry = false, overfull = false;
        for (int t = 0; t <= minute; t++) {
            if (t > 0) fullness = Math.max(0, fullness - loss(care, t - 1));
            fullness = Math.min(100, fullness + gains[t]);
            low = fullness < 20 ? low + 1 : 0;
            high = fullness >= 90 ? high + 1 : 0;
            hungry |= low >= 120;
            overfull |= high >= 60;
            if (fullness >= 40 && fullness < 80) comfort++;
        }
        int satiety = (int)Math.round(fullness);
        int sleep = switch (care.sleep) { case "good" -> 3; case "poor" -> -4; default -> 0; };
        int skipped = (int)windows.stream().filter(Window::skipped).count();
        boolean complete = !windows.isEmpty() && windows.stream().allMatch(Window::eaten);
        // 没确认的餐次不扣分。小食不会完成用户的饮食任务。
        int food = (complete ? 2 : 0) + (comfort >= 720 && shared > 0 ? 1 : 0)
                - Math.min(6, skipped * 2) - (hungry && skipped > 0 ? 3 : 0) - (overfull ? 2 : 0);
        long seconds = facts.workouts.stream().mapToLong(Exercise::seconds).sum();
        boolean planned = !care.targets.isEmpty();
        boolean done = planned && care.targets.stream().allMatch(t -> met(t, facts.workouts));
        boolean missed = planned && care.skipWorkout && seconds == 0;
        int exercise = done ? 2 : seconds > 0 ? 1 : missed && base.missedWorkout() ? -2 : 0;
        int health = Math.clamp(base.score() + Math.clamp(sleep + food + exercise, -10, 7), 0, 100);
        int mood = 68 + Math.min(shared * 5, 10) + care.pats * 3 + (seconds > 0 ? 5 : 0)
                + (complete ? 5 : 0) + sleep - (satiety < 20 ? 12 : satiety < 40 ? 5 : satiety >= 90 ? 8 : 0)
                + switch (base.status()) { case "sick" -> -25; case "recovering" -> -5; default -> 0; };
        return new Report(health, base.status(), satiety, Math.clamp(mood, 0, 100), care.sleep,
                windows, Math.clamp(seconds / 60, 0, Integer.MAX_VALUE), planned, done, missed, stock, health - base.score(),
                sleep, food, exercise, hungry, overfull);
    }
}
