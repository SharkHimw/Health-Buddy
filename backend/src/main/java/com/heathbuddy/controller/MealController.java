package com.heathbuddy.controller;

import com.heathbuddy.common.Result;
import com.heathbuddy.model.MealRecord;
import com.heathbuddy.service.MealService;
import com.heathbuddy.service.MealRecognitionService;
import com.heathbuddy.service.UserService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/** 查询、保存和删除当前账号的饮食记录。 */
@RestController
@RequestMapping("/api/meals")
public class MealController {
    private final MealService mealService;
    private final UserService userService;
    private final MealRecognitionService recognition;

    public MealController(MealService mealService, UserService userService, MealRecognitionService recognition) {
        this.mealService = mealService;
        this.userService = userService;
        this.recognition = recognition;
    }

    @PostMapping(value = "/recognize", consumes = "multipart/form-data")
    public Result<MealRecognitionService.Preview> recognize(@RequestParam("file") MultipartFile file,
            @RequestParam(defaultValue = "false") boolean sharePhoto, Authentication authentication) {
        userService.requireUserId(authentication);
        if (!sharePhoto) throw new IllegalArgumentException("请先同意将本次照片发送给 DeepSeek。");
        return Result.ok(recognition.recognize(file));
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
