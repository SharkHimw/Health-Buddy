package com.heathbuddy.controller;

import com.heathbuddy.common.Result;
import com.heathbuddy.service.InventoryService;
import com.heathbuddy.service.InventoryService.Bag;
import com.heathbuddy.service.UserService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/inventory")
public class InventoryController {
    private final InventoryService inventory;
    private final UserService users;

    public InventoryController(InventoryService inventory, UserService users) {
        this.inventory = inventory;
        this.users = users;
    }

    @GetMapping
    public Result<Bag> read(Authentication auth) {
        return Result.ok(inventory.read(users.requireUserId(auth)));
    }

    @PostMapping
    public Result<Bag> change(Authentication auth, @RequestBody InventoryService.Command command) {
        return Result.ok(inventory.execute(users.requireUserId(auth),command));
    }
}
