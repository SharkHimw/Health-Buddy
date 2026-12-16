package com.heathbuddy.controller;

import com.heathbuddy.common.Result;
import com.heathbuddy.model.TaskPlan;
import com.heathbuddy.service.PlanService;
import com.heathbuddy.service.UserService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** 查询、新增、编辑和删除当前账号的任务计划。 */
@RestController
@RequestMapping("/api/plans")
public class PlanController {
    private final PlanService planService;
    private final UserService userService;

    public PlanController(PlanService planService, UserService userService) {
        this.planService = planService;
        this.userService = userService;
    }

    @GetMapping
    public Result<List<TaskPlan>> list(Authentication authentication) {
        String userId = userService.requireUserId(authentication);
        return Result.ok(planService.findAll(userId));
    }

    @PostMapping
    public Result<TaskPlan> create(@RequestBody TaskPlan plan,
                                   @RequestParam(defaultValue = "false") boolean importing,
                                   Authentication authentication) {
        String userId = userService.requireUserId(authentication);
        return Result.ok(planService.create(userId, plan, importing));
    }

    @PutMapping
    public Result<TaskPlan> update(@RequestBody TaskPlan plan, Authentication authentication) {
        String userId = userService.requireUserId(authentication);
        return Result.ok(planService.update(userId, plan));
    }

    @DeleteMapping
    public Result<Void> remove(@RequestParam String id, Authentication authentication) {
        planService.delete(userService.requireUserId(authentication), id);
        return Result.ok();
    }
}
