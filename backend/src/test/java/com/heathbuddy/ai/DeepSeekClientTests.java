package com.heathbuddy.ai;

import com.heathbuddy.common.ApiException;
import com.heathbuddy.model.ChatMessage;
import com.heathbuddy.model.UserProfile;
import com.heathbuddy.service.PetHealthService;
import com.heathbuddy.service.ChatService;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.json.JsonMapper;

import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayDeque;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class DeepSeekClientTests {
    private final JsonMapper json = new JsonMapper();
    private final Queue<String> responses = new ArrayDeque<>();
    private final HttpClient http = mock(HttpClient.class);
    private final DeepSeekClient client = new DeepSeekClient("test-key", "deepseek-flash", json);
    private final ChatService chat = new ChatService(client, mock(PetHealthService.class));
    private static final String VALID = """
            {"topic":"health","reply":"今天想聊点什么？"}
            """;

    @SuppressWarnings("unchecked")
    DeepSeekClientTests() {
        ReflectionTestUtils.setField(client, "http", http);
        when(http.sendAsync(any(HttpRequest.class), any(HttpResponse.BodyHandler.class))).thenAnswer(call -> {
            HttpResponse<String> result = mock(HttpResponse.class);
            when(result.statusCode()).thenReturn(200);
            when(result.body()).thenReturn(responses.remove());
            return CompletableFuture.completedFuture(result);
        });
    }

    private void answer(String reason, String content) {
        responses.add(json.writeValueAsString(Map.of("choices", List.of(Map.of(
                "finish_reason", reason, "message", Map.of("content", content))))));
    }

    private String ask(String question) {
        return chat.reply(List.of(new ChatMessage("user", question)),
                new UserProfile("22", "test", null, null, "ACTIVE", null, null), 0);
    }

    @Test
    void acceptsCompleteChatReplies() {
        for (String question : List.of("你好，今天下雨能做什么？", "你可以给我一些运动建议吗？", "帮我制定一个为期七天的跑步计划。")) {
            answer("stop", VALID);
            assertEquals("今天想聊点什么？", ask(question));
            assertTrue(responses.isEmpty());
        }
    }

    @Test
    void retriesWhitespaceOnlyOnce() {
        answer("stop", "    \n ");
        answer("stop", VALID);
        assertEquals("今天想聊点什么？", ask("你好，今天下雨能做什么？"));
        assertTrue(responses.isEmpty());
        answer("stop", "");
        answer("stop", " ");
        var failure = assertThrows(ApiException.class, () -> ask("你可以给我一些运动建议吗？"));
        assertTrue(failure.getMessage().contains("空"));
        assertTrue(responses.isEmpty());
    }

    @Test
    void neverReturnsATruncatedReply() {
        answer("length", VALID);
        answer("length", "{");
        var failure = assertThrows(ApiException.class, () -> ask("帮我制定一个为期七天的跑步计划。"));
        assertTrue(failure.getMessage().contains("截断"));
        assertTrue(responses.isEmpty());
    }

    @Test
    void recoversFromInterruptedGeneration() {
        for (String reason : List.of("length", "insufficient_system_resource", "aborted")) {
            answer(reason, "{");
            answer("stop", VALID);
            assertEquals("今天想聊点什么？", ask("你可以给我一些运动建议吗？"));
            assertTrue(responses.isEmpty());
        }
    }

    @Test
    void neverResendsPhotosOrRetriesUnknownResponseShapes() {
        answer("stop", " ");
        var failure = assertThrows(ApiException.class, () -> client.imageJson("test", new byte[]{1}));
        assertTrue(failure.getMessage().contains("空"));
        responses.add("{\"choices\":[]}");
        assertTrue(assertThrows(ApiException.class, () -> ask("测试")).getMessage().contains("格式"));
        answer("tool_calls", VALID);
        assertTrue(assertThrows(ApiException.class, () -> ask("测试")).getMessage().contains("格式"));
    }

    @Test
    void doesNotRetryFilteredOrMalformedResponses() {
        answer("content_filter", "");
        assertEquals(HttpStatus.UNPROCESSABLE_CONTENT, assertThrows(ApiException.class, () -> ask("测试")).status());
        for (String invalid : List.of(VALID + "{}", "{\"reply\":1,\"reply\":2,\"topic\":\"health\"}")) {
            answer("stop", invalid);
            assertEquals(HttpStatus.BAD_GATEWAY, assertThrows(ApiException.class, () -> ask("测试")).status());
        }
    }
}
