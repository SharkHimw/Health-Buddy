package com.heathbuddy.controller;

import com.heathbuddy.common.Result;
import com.heathbuddy.model.PetHealth.Report;
import com.heathbuddy.model.PetHealth.StatusDay;
import java.util.List;
import com.heathbuddy.service.PetHealthService;
import com.heathbuddy.service.UserService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/pet-health")
public class PetHealthController {
    private final PetHealthService health;
    private final UserService users;

    public PetHealthController(PetHealthService health, UserService users) {
        this.health = health;
        this.users = users;
    }

    @GetMapping
    public Result<Report> read(Authentication auth) {
        return Result.ok(health.update(users.requireUserId(auth), null));
    }

    @GetMapping("/history")
    public Result<List<StatusDay>> history(Authentication auth) {
        return Result.ok(health.history(users.requireUserId(auth)));
    }

    @PostMapping
    public Result<Report> care(Authentication auth, @RequestBody PetHealthService.Action action) {
        return Result.ok(health.update(users.requireUserId(auth), action));
    }
}
