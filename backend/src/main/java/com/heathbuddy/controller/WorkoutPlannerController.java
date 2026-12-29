package com.heathbuddy.controller;

import com.heathbuddy.common.Result;
import com.heathbuddy.service.UserService;
import com.heathbuddy.service.WorkoutPlanner;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class WorkoutPlannerController {
    private final UserService users;

    public WorkoutPlannerController(UserService users) {
        this.users = users;
    }

    @PostMapping("/api/plans/recommendation")
    public Result<WorkoutPlanner.Comparison> recommend(@RequestBody WorkoutPlanner.Request request,
                                                       Authentication authentication) {
        users.requireUserId(authentication);
        return Result.ok(WorkoutPlanner.compare(request));
    }
}
