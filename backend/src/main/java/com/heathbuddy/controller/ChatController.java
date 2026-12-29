package com.heathbuddy.controller;

import com.heathbuddy.common.Result;
import com.heathbuddy.model.ChatMessage;
import com.heathbuddy.service.ChatService;
import com.heathbuddy.service.ChatBattery;
import org.springframework.web.bind.annotation.GetMapping;
import com.heathbuddy.service.PlanConversation;
import com.heathbuddy.service.ChatWorkoutService;
import com.heathbuddy.service.UserService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;

import java.util.List;

@RestController
@RequestMapping("/api/chat")
public class ChatController {
    private final ChatBattery battery;
    private final ChatService chatService;
    private final ChatWorkoutService workoutService;
    private final UserService userService;
    private final PlanConversation conversation;

    public ChatController(ChatService chatService, ChatWorkoutService workoutService, UserService userService,
                          PlanConversation conversation, ChatBattery battery) {
        this.battery = battery;
        this.conversation = conversation;
        this.chatService = chatService;
        this.workoutService = workoutService;
        this.userService = userService;
    }

    @GetMapping("/battery")
    public Result<ChatBattery.Status> battery(Authentication authentication) {
        return Result.ok(battery.status(userService.requireUserId(authentication)));
    }

    @PostMapping("/battery/recharge")
    public Result<ChatBattery.Status> recharge(Authentication authentication) {
        return Result.ok(battery.recharge(userService.requireUserId(authentication)));
    }

    @PostMapping
    public Result<String> chat(@RequestBody List<ChatMessage> messages, Authentication authentication,
                               @RequestParam(name = "feedingBonus", defaultValue = "0") int feedingBonus) {
        var user = userService.currentProfile(authentication);
        return Result.ok(battery.call(user.id(), ChatBattery.CHAT,
                level -> chatService.reply(messages, user, feedingBonus, level), answer -> ChatBattery.CHAT));
    }

    @PostMapping("/turn")
    public Result<PlanConversation.Answer> turn(@RequestBody PlanConversation.Request request,
                                                Authentication authentication) {
        var user = userService.currentProfile(authentication);
        return Result.ok(battery.call(user.id(), ChatBattery.CHAT,
                level -> conversation.respond(request, user, level), ChatBattery::turnCost));
    }

    @PostMapping("/summary")
    public Result<ChatWorkoutService.Analysis> summary(@RequestBody JsonNode request, Authentication authentication) {
        return Result.ok(workoutService.preview(userService.requireUserId(authentication), request));
    }

    @PostMapping("/analysis")
    public Result<ChatWorkoutService.Analysis> analyze(@RequestBody JsonNode request, Authentication authentication) {
        var user = userService.currentProfile(authentication);
        return Result.ok(battery.call(user.id(), ChatBattery.ANALYSIS,
                level -> workoutService.analyze(user.id(), request, user.pet()),
                answer -> answer.summary().sessions() == 0 ? 0 : ChatBattery.ANALYSIS));
    }

    @PostMapping("/plan")
    public Result<ChatWorkoutService.Plan> plan(@RequestBody JsonNode request, Authentication authentication) {
        var user = userService.currentProfile(authentication);
        return Result.ok(battery.call(user.id(), ChatBattery.DRAFT,
                level -> workoutService.plan(user.id(), request, user.pet()), answer -> ChatBattery.DRAFT));
    }
}
