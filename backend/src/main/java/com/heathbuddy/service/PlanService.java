package com.heathbuddy.service;

import com.heathbuddy.common.ApiException;
import com.heathbuddy.model.TaskPlan;
import com.heathbuddy.repository.PlanRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** 管理任务计划及其校验、版本冲突处理。 */
@Service
public class PlanService {
    private final PlanRepository planRepository;

    public PlanService(PlanRepository planRepository) {
        this.planRepository = planRepository;
    }

    public List<TaskPlan> findAll(String userId) {
        return planRepository.findAll(userId);
    }

    @Transactional
    public TaskPlan create(String userId, TaskPlan plan, boolean importing) {
        PlanRules.validate(plan, importing);
        planRepository.insert(userId, plan, PlanRules.start(plan), PlanRules.end(plan));
        return find(userId, plan.id());
    }

    @Transactional
    public TaskPlan update(String userId, TaskPlan plan) {
        if (plan.revision() == null || plan.revision() < 1) {
            throw new IllegalArgumentException("计划版本不正确");
        }
        TaskPlan current = find(userId, plan.id());
        boolean legacyWeek = "week".equals(current.period()) && current.details().tasks() == null;
        PlanRules.validate(plan, legacyWeek);
        if (!planRepository.update(userId, plan, PlanRules.start(plan), PlanRules.end(plan))) {
            throw new ApiException(HttpStatus.CONFLICT, "这项计划已在其他页面更改，请重新打开后再编辑");
        }
        return find(userId, plan.id());
    }

    public void delete(String userId, String id) {
        PlanRules.validateId(id);
        planRepository.delete(userId, id);
    }

    private TaskPlan find(String userId, String id) {
        return planRepository.findById(userId, id)
                .orElseThrow(() -> new ApiException(HttpStatus.GONE, "这项计划已删除"));
    }
}
