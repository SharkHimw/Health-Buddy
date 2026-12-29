package com.heathbuddy.service;

import com.heathbuddy.model.WorkoutRecord;
import com.heathbuddy.repository.ChatBatteryRepository;
import com.heathbuddy.repository.PlanRepository;
import com.heathbuddy.repository.PlanRepository.Scheduled;
import com.heathbuddy.repository.WorkoutRepository;
import com.heathbuddy.repository.WorkoutRepository.Completed;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static com.heathbuddy.model.PetGrowth.ZONE;

/** 只在运动保存事务中结算，打卡、浏览聊天、补录往日记录不触发奖励。 */
@Service
public class WorkoutCharge {
    private static final Set<String> TYPES = Set.of("exercise", "walk", "run");
    private final ChatBatteryRepository ledger;
    private final PlanRepository plans;
    private final WorkoutRepository workouts;

    public WorkoutCharge(ChatBatteryRepository ledger, PlanRepository plans, WorkoutRepository workouts) {
        this.ledger = ledger;
        this.plans = plans;
        this.workouts = workouts;
    }

    public void onSaved(String user, WorkoutRecord record) {
        Instant now = Instant.now();
        var day = now.atOffset(ZONE).toLocalDate();
        var from = day.atStartOfDay().toInstant(ZONE);
        if (record.at().isBefore(from) || record.at().isAfter(now) || record.startedAt().isAfter(record.at())) return;
        var schedule = plans.scheduled(user, day);
        if (schedule.isEmpty() || ledger.balance(user, day).earned() > 0) return;
        var records = workouts.recordedBetween(user, from, now);
        if (achieved(schedule, records, day.getDayOfWeek().getValue())) ledger.reward(user, day);
    }

    private record Target(Instant created, String type, String metric, double total) {
        boolean complete(List<Completed> records) {
            boolean distance = "distance".equals(metric);
            var sum = records.stream()
                    .filter(r -> !r.started().isBefore(created) && ("exercise".equals(type) || type.equals(r.type())))
                    .mapToDouble(r -> distance ? r.km() : r.seconds()).sum();
            return distance ? Math.round(sum * 1_000_000) / 1_000_000d >= total : sum >= total * 60;
        }
    }

    static boolean achieved(List<Scheduled> schedule, List<Completed> records, int weekday) {
        var targets = new ArrayList<Target>();
        for (var item : schedule) {
            var detail = item.plan().details();
            if (detail.tasks() != null) {
                for (var task : detail.tasks()) {
                    if (task.weekdays().contains(weekday) && TYPES.contains(task.type())) {
                        targets.add(new Target(item.createdAt(), task.type(), task.metric(), task.total()));
                    }
                }
            } else if ("day".equals(item.plan().period()) && TYPES.contains(detail.type())) {
                targets.add(new Target(item.createdAt(), detail.type(), detail.metric(), detail.total()));
            }
        }
        return !targets.isEmpty() && targets.stream().allMatch(t -> t.complete(records));
    }
}
