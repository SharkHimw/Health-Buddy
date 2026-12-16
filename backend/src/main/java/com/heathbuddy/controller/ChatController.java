package com.heathbuddy.controller;

import com.heathbuddy.common.Result;
import com.heathbuddy.model.ChatMessage;
import com.heathbuddy.service.ChatService;
import com.heathbuddy.service.ChatWorkoutService;
import com.heathbuddy.service.UserService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;

import java.util.List;

@RestController
@RequestMapping("/api/chat")
public class ChatController {
    private final ChatService chatService;
    private final ChatWorkoutService workoutService;
    private final UserService userService;

    public ChatController(ChatService chatService, ChatWorkoutService workoutService, UserService userService) {
        this.chatService = chatService;
        this.workoutService = workoutService;
        this.userService = userService;
    }

    @PostMapping
    public Result<String> chat(@RequestBody List<ChatMessage> messages, Authentication authentication) {
        userService.requireUserId(authentication);
        return Result.ok(chatService.reply(messages));
    }

    @PostMapping("/analysis")
    public Result<ChatWorkoutService.Analysis> analyze(@RequestBody JsonNode request, Authentication authentication) {
        return Result.ok(workoutService.analyze(userService.requireUserId(authentication), request));
    }

    @PostMapping("/plan")
    public Result<ChatWorkoutService.Plan> plan(@RequestBody JsonNode request, Authentication authentication) {
        return Result.ok(workoutService.plan(userService.requireUserId(authentication), request));
    }
}
