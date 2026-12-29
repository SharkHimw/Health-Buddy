package com.heathbuddy.controller;

import com.heathbuddy.common.Result;
import com.heathbuddy.model.PetGrowth;
import com.heathbuddy.model.WorkoutRecord;
import com.heathbuddy.model.WorkoutRequest;
import com.heathbuddy.model.WorkoutRoute;
import com.heathbuddy.service.UserService;
import com.heathbuddy.service.WorkoutService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** 查询、保存和删除当前账号的跑步、步行记录。 */
@RestController
@RequestMapping("/api/workouts")
public class WorkoutController {
    private final WorkoutService workoutService;
    private final UserService userService;

    public WorkoutController(WorkoutService workoutService, UserService userService) {
        this.workoutService = workoutService;
        this.userService = userService;
    }

    @PostMapping
    public Result<WorkoutRecord> save(@RequestBody WorkoutRequest request, Authentication authentication) {
        return Result.ok(workoutService.save(userService.requireUserId(authentication), request));
    }

    @GetMapping("/growth")
    public Result<PetGrowth> growth(Authentication authentication) {
        return Result.ok(workoutService.growth(userService.requireUserId(authentication)));
    }

    @GetMapping
    public Result<List<WorkoutRecord>> list(@RequestParam(name = "type", required = false) String type,
                                           Authentication authentication) {
        return Result.ok(workoutService.list(userService.requireUserId(authentication), type));
    }

    @GetMapping("/route")
    public Result<WorkoutRoute> route(@RequestParam String id, Authentication authentication) {
        return Result.ok(workoutService.route(userService.requireUserId(authentication), id));
    }

    @DeleteMapping
    public Result<Void> remove(@RequestParam String id, Authentication authentication) {
        workoutService.remove(userService.requireUserId(authentication), id);
        return Result.ok();
    }
}
