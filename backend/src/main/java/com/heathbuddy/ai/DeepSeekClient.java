package com.heathbuddy.ai;

import com.heathbuddy.common.ApiException;
import com.heathbuddy.model.ChatMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/** 负责 DeepSeek 的 HTTP 请求、认证和回复解析。 */
@Component
public class DeepSeekClient {
    private static final Logger log = LoggerFactory.getLogger(DeepSeekClient.class);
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
        return complete(model, messages, maxTokens, true);
    }

    public JsonNode imageJson(String prompt, byte[] jpeg) {
        return complete("deepseek-flash", imageMessages(prompt, jpeg), 1400, false);
    }

    static List<?> imageMessages(String prompt, byte[] jpeg) {
        var image = "data:image/jpeg;base64," + Base64.getEncoder().encodeToString(jpeg);
        return List.of(new ChatMessage("system", prompt), Map.of("role", "user", "content", List.of(
                Map.of("type", "text", "text", "请判断这张照片中有无真实餐食，按约定返回 JSON。"),
                Map.of("type", "image_url", "image_url", Map.of("url", image)))));
    }

    private JsonNode complete(String selectedModel, List<?> messages, int maxTokens, boolean retryText) {
        if (apiKey.isBlank()) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "请先在后端配置 DeepSeek API Key。");
        }

        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(TIMEOUT_SECONDS);
        try {
            for (int attempt = 1; ; attempt++) {
                var choice = send(selectedModel, messages, maxTokens, deadline).path("choices").path(0);
                String reason = choice.path("finish_reason").asString("");
                var content = choice.path("message").path("content");
                if ("stop".equals(reason) && content.isString() && !content.asString().isBlank()) {
                    return json.reader()
                            .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS, DeserializationFeature.FAIL_ON_READING_DUP_TREE_KEY)
                            .readTree(content.asString().strip());
                }
                if ("content_filter".equals(reason)) {
                    throw new ApiException(HttpStatus.UNPROCESSABLE_CONTENT, "AI 暂时无法回复这条消息。你可以换个健康话题。");
                }
                // 只记录已知状态，不记录对话、模型原文、图片或密钥。
                var cause = failureReason(reason, content);
                boolean retry = retryText && attempt == 1 && cause != Failure.INVALID
                        && deadline - System.nanoTime() > TimeUnit.SECONDS.toNanos(3);
                log.warn("DeepSeek incomplete response: cause={}, attempt={}, maxTokens={}, retry={}",
                        cause, attempt, maxTokens, retry);
                if (!retry) throw new ApiException(HttpStatus.BAD_GATEWAY, cause.message);
                if (cause == Failure.LENGTH) maxTokens *= 2;
            }
        } catch (JacksonException failure) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "暂时无法读取 AI 回复，请稍后重试。");
        }
    }

    private enum Failure {
        EMPTY("AI 返回了空白回复，请重新发送。"),
        LENGTH("AI 回复被截断了，请缩短问题或分开提问。"),
        ABORTED("AI 服务中断了本次回复，请稍后重试。"),
        BUSY("AI 服务繁忙，回复中断了，请稍后重试。"),
        INVALID("AI 返回的数据格式异常，请稍后重试。");

        final String message;
        Failure(String message) { this.message = message; }
    }

    private static Failure failureReason(String reason, JsonNode content) {
        return switch (reason) {
            case "stop" -> content.isString() || content.isNull() ? Failure.EMPTY : Failure.INVALID;
            case "length" -> Failure.LENGTH;
            case "insufficient_system_resource" -> Failure.BUSY;
            case "aborted" -> Failure.ABORTED;
            default -> Failure.INVALID;
        };
    }

    private JsonNode send(String selectedModel, List<?> messages, int maxTokens, long deadline) {
        Map<String, Object> payload = Map.of(
                "model", selectedModel,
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
            var response = pending.get(deadline - System.nanoTime(), TimeUnit.NANOSECONDS);
            return switch (response.statusCode()) {
                case 200 -> json.readTree(response.body());
                case 401, 403 -> throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "DeepSeek 验证失败，请检查后端密钥。");
                case 402 -> throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "DeepSeek API 余额不足。");
                case 429 -> throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "AI 请求较多，请稍等再试。");
                default -> throw new ApiException(HttpStatus.BAD_GATEWAY, "AI 服务暂时无法回复，请稍后重试。");
            };
        } catch (TimeoutException failure) {
            pending.cancel(true);
            throw new ApiException(HttpStatus.GATEWAY_TIMEOUT, "等待 AI 回复超时，请稍后重试。");
        } catch (InterruptedException failure) {
            pending.cancel(true);
            Thread.currentThread().interrupt();
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "本次 AI 请求已中断，请重试。");
        } catch (ExecutionException failure) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "暂时无法连接 DeepSeek，请稍后重试。");
        }
    }
}
