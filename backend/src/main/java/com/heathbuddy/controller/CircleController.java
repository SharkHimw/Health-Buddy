package com.heathbuddy.controller;

import com.heathbuddy.common.Result;
import com.heathbuddy.service.CircleService;
import com.heathbuddy.service.CircleService.*;
import com.heathbuddy.service.UserService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/circles")
public class CircleController {
    private final CircleService circles;
    private final UserService users;

    public CircleController(CircleService circles, UserService users) {
        this.circles = circles;
        this.users = users;
    }

    private String user(Authentication auth) { return users.requireUserId(auth); }
    public record Invite(String code) {}
    public record Switch(boolean on) {}

    @GetMapping
    public Result<State> state(Authentication auth) { return Result.ok(circles.state(user(auth))); }

    @GetMapping("/discover")
    public Result<List<Candidate>> discover(Authentication auth, @RequestParam(defaultValue="") String q) {
        return Result.ok(circles.discover(user(auth),q));
    }

    @PostMapping
    public Result<String> create(Authentication auth, @RequestBody Settings settings) {
        return Result.ok(circles.create(user(auth),settings));
    }

    @PostMapping("/join")
    public Result<String> join(Authentication auth, @RequestBody Invite invite) {
        return Result.ok(circles.join(user(auth),invite.code()));
    }

    @PutMapping("/{id}")
    public Result<Void> update(Authentication auth, @PathVariable String id, @RequestBody Settings settings) {
        circles.update(user(auth),id,settings);
        return Result.ok();
    }

    @PostMapping("/{id}/invite")
    public Result<Void> rotate(Authentication auth, @PathVariable String id) {
        circles.rotate(user(auth),id);
        return Result.ok();
    }

    @PutMapping("/{id}/application")
    public Result<Void> apply(Authentication auth, @PathVariable String id, @RequestBody Switch value) {
        circles.apply(user(auth),id,value.on());
        return Result.ok();
    }

    @PostMapping("/{id}/requests/{request}")
    public Result<Void> review(Authentication auth, @PathVariable String id, @PathVariable String request, @RequestBody Switch value) {
        circles.review(user(auth),id,request,value.on());
        return Result.ok();
    }

    @PutMapping("/{id}/select")
    public Result<Void> select(Authentication auth, @PathVariable String id) {
        circles.select(user(auth),id);
        return Result.ok();
    }

    @PutMapping("/{id}/privacy")
    public Result<Void> privacy(Authentication auth, @PathVariable String id, @RequestBody Privacy privacy) {
        circles.privacy(user(auth),id,privacy);
        return Result.ok();
    }

    @PutMapping("/{id}/read")
    public Result<Void> read(Authentication auth, @PathVariable String id) {
        circles.read(user(auth),id);
        return Result.ok();
    }

    @DeleteMapping("/{id}/members/{member}")
    public Result<Void> remove(Authentication auth,@PathVariable String id,@PathVariable String member) {
        circles.remove(user(auth),id,member);
        return Result.ok();
    }

    @PutMapping("/{id}/owner/{member}")
    public Result<Void> transfer(Authentication auth,@PathVariable String id,@PathVariable String member) {
        circles.transfer(user(auth),id,member);
        return Result.ok();
    }

    @DeleteMapping("/{id}")
    public Result<Void> dissolve(Authentication auth,@PathVariable String id) {
        circles.dissolve(user(auth),id);
        return Result.ok();
    }

    @PutMapping("/{id}/members/{member}/{kind}")
    public Result<Void> react(Authentication auth,@PathVariable String id,@PathVariable String member,
                              @PathVariable String kind,@RequestBody Switch value) {
        circles.react(user(auth),id,member,kind,value.on());
        return Result.ok();
    }

    @PostMapping("/{id}/events")
    public Result<Void> host(Authentication auth,@PathVariable String id,@RequestBody Meeting meeting) {
        circles.host(user(auth),id,meeting);
        return Result.ok();
    }

    @PutMapping("/{id}/events/{event}")
    public Result<Void> attend(Authentication auth,@PathVariable String id,@PathVariable String event,@RequestBody Switch value) {
        circles.attend(user(auth),id,event,value.on());
        return Result.ok();
    }
}
