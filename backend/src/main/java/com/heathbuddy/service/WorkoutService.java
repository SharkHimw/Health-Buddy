package com.heathbuddy.service;

import com.heathbuddy.common.ApiException;
import com.heathbuddy.model.PetGrowth;
import com.heathbuddy.model.WorkoutRecord;
import com.heathbuddy.model.WorkoutRequest;
import com.heathbuddy.model.WorkoutRoute;
import com.heathbuddy.repository.WorkoutRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** 校验运动记录，处理重复保存及按类型查询。 */
@Service
public class WorkoutService {
    private final WorkoutRepository workoutRepository;

    private final PetHealthService health;
    private final WorkoutCharge charge;

    public WorkoutService(WorkoutRepository workoutRepository, PetHealthService health, WorkoutCharge charge) {
        this.charge = charge;
        this.workoutRepository = workoutRepository;
        this.health = health;
    }

    @Transactional
    public WorkoutRecord save(String userId, WorkoutRequest request) {
        validateId(request.id());
        validateType(request.type());
        if (request.route() != null) request.route().validate();
        if (request.startedAt() == null || request.at() == null) {
            throw new IllegalArgumentException("开始时间和记录时间不能为空");
        }
        Double seconds = request.elapsedSeconds();
        if (seconds == null || !Double.isFinite(seconds) || seconds < 1 ||
                seconds > Integer.MAX_VALUE || seconds != Math.rint(seconds)) {
            throw new IllegalArgumentException("运动时长必须是大于 0 的整数秒");
        }
        validateMetric(request.distanceKm(), "距离");
        validateMetric(request.estimatedCalories(), "热量");
        Double steps = request.steps();
        if (steps != null && (!Double.isFinite(steps) || steps < 0 || steps > Integer.MAX_VALUE || steps != Math.rint(steps))) {
            throw new IllegalArgumentException("步数必须是非负整数，未测量时请传 null");
        }
        String adopted = workoutRepository.lockPet(userId);
        health.update(userId, null);
        var before = PetGrowth.from(adopted, workoutRepository.growthDays(userId));
        var saved = workoutRepository.insert(userId, request)
                .orElseThrow(() -> new ApiException(HttpStatus.GONE, "这条运动记录已删除"));
        var after = settle(userId, adopted);
        charge.onSaved(userId, saved);
        String day = saved.startedAt().atOffset(PetGrowth.ZONE).toLocalDate().toString();
        return saved.withGrowth(after.changeSince(before, day, workoutRepository.growthPaused(userId, day)));
    }

    private PetGrowth settle(String userId, String adopted) {
        var growth = PetGrowth.from(adopted, workoutRepository.growthDays(userId));
        if (adopted != null) workoutRepository.updateGrowth(userId, growth);
        return growth;
    }

    @Transactional
    public PetGrowth growth(String userId) {
        return settle(userId, workoutRepository.lockPet(userId));
    }

    @Transactional
    public void remove(String userId, String id) {
        validateId(id);
        String adopted = workoutRepository.lockPet(userId);
        workoutRepository.remove(userId, id);
        settle(userId, adopted);
    }

    private static void validateId(String id) {
        if (id == null || id.isBlank() || id.length() > 200) {
            throw new IllegalArgumentException("记录编号不能为空，且不能超过 200 个字符");
        }
    }

    public List<WorkoutRecord> list(String userId, String type) {
        if (type != null) validateType(type);
        return workoutRepository.list(userId, type);
    }

    public WorkoutRoute route(String userId, String id) {
        validateId(id);
        return workoutRepository.route(userId, id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "未找到这条运动路线"));
    }

    private static void validateType(String type) {
        if (!"run".equals(type) && !"walk".equals(type)) {
            throw new IllegalArgumentException("运动类型仅支持 run（跑步）或 walk（步行）");
        }
    }

    private static void validateMetric(Double value, String name) {
        if (value != null && (!Double.isFinite(value) || value < 0)) {
            throw new IllegalArgumentException(name + "必须是非负数字，未测量时请传 null");
        }
    }
}
