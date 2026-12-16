package com.heathbuddy.controller;

import com.heathbuddy.common.Result;
import com.heathbuddy.model.MealRecord;
import com.heathbuddy.service.MealService;
import com.heathbuddy.service.UserService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** 查询、保存和删除当前账号的饮食记录。 */
@RestController
@RequestMapping("/api/meals")
public class MealController {
    private final MealService mealService;
    private final UserService userService;

    public MealController(MealService mealService, UserService userService) {
        this.mealService = mealService;
        this.userService = userService;
    }

    @GetMapping
    public Result<List<MealRecord>> list(Authentication authentication) {
        String userId = userService.requireUserId(authentication);
        return Result.ok(mealService.findAll(userId));
    }

    @PostMapping
    public Result<MealRecord> save(@RequestBody MealRecord meal,
                                   @RequestParam(defaultValue = "false") boolean importing,
                                   Authentication authentication) {
        String userId = userService.requireUserId(authentication);
        return Result.ok(mealService.save(userId, meal, importing));
    }

    @DeleteMapping
    public Result<Void> remove(@RequestParam String id, Authentication authentication) {
        mealService.delete(userService.requireUserId(authentication), id);
        return Result.ok();
    }
}
