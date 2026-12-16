package com.heathbuddy.ai;

import com.heathbuddy.common.ApiException;
import com.heathbuddy.model.ChatMessage;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/** 负责 DeepSeek 的 HTTP 请求、认证和回复解析。 */
@Component
public class DeepSeekClient {
    private static final URI CHAT_ENDPOINT = URI.create("https://api.deepseek.com/chat/completions");
    private static final int TIMEOUT_SECONDS = 35;

    private final String apiKey;
    private final String model;
    private final ObjectMapper json;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    public DeepSeekClient(@Value("${app.ai.deepseek.api-key}") String apiKey,
                          @Value("${app.ai.deepseek.model}") String model, ObjectMapper json) {
        this.apiKey = apiKey.strip();
        this.model = model;
        this.json = json;
    }

    public JsonNode chatJson(List<ChatMessage> messages, int maxTokens) {
        if (apiKey.isBlank()) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "聊天暂未开通，请在后端配置 DeepSeek API Key。");
        }

        try {
            HttpResponse<String> response = send(messages, maxTokens);
            switch (response.statusCode()) {
                case 200 -> { return readJsonReply(response.body()); }
                case 401, 403 -> throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "DeepSeek 验证失败，请检查后端密钥。");
                case 402 -> throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "DeepSeek API 余额不足。");
                case 429 -> throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "聊天请求较多，请稍等再试。");
                default -> throw new ApiException(HttpStatus.BAD_GATEWAY, "AI 服务暂时无法回复，请稍后重试。");
            }
        } catch (JacksonException failure) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "暂时无法读取 AI 回复，请稍后重试。");
        }
    }

    private HttpResponse<String> send(List<ChatMessage> messages, int maxTokens) {
        Map<String, Object> payload = Map.of(
                "model", model,
                "messages", messages,
                "thinking", Map.of("type", "disabled"),
                "response_format", Map.of("type", "json_object"),
                "max_tokens", maxTokens,
                "stream", false
        );
        HttpRequest request = HttpRequest.newBuilder(CHAT_ENDPOINT)
                .header("Authorization", "Bearer " + apiKey)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(payload)))
                .build();
        var pending = http.sendAsync(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        try {
            return pending.get(TIMEOUT_SECONDS, TimeUnit.SECONDS);
        } catch (TimeoutException failure) {
            pending.cancel(true);
            throw new ApiException(HttpStatus.GATEWAY_TIMEOUT, "等待 AI 回复超时，请稍后重试。");
        } catch (InterruptedException failure) {
            pending.cancel(true);
            Thread.currentThread().interrupt();
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "本次聊天请求已中断，请重试。");
        } catch (ExecutionException failure) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "暂时无法连接 DeepSeek，请稍后重试。");
        }
    }

    private JsonNode readJsonReply(String body) {
        var choice = json.readTree(body).path("choices").path(0);
        String reason = choice.path("finish_reason").asString("");
        if ("content_filter".equals(reason)) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_CONTENT, "AI 暂时无法回复这条消息。你可以换个健康话题。");
        }
        String reply = choice.path("message").path("content").asString("").strip();
        if (reply.isEmpty() || !"stop".equals(reason)) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "AI 没有完成回复，请稍后重试。");
        }
        return json.reader()
                .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS, DeserializationFeature.FAIL_ON_READING_DUP_TREE_KEY)
                .readTree(reply);
    }
}
