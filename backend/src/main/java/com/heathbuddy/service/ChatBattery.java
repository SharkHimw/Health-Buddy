package com.heathbuddy.service;

import com.heathbuddy.common.ApiException;
import com.heathbuddy.repository.ChatBatteryRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.util.UUID;
import java.util.function.IntFunction;
import java.util.function.ToIntFunction;

import static com.heathbuddy.model.PetGrowth.ZONE;

@Service
public class ChatBattery {
    public static final int CHAT = 4, EDIT = 5, ANALYSIS = 8, DRAFT = 12;
    private final ChatBatteryRepository repo;

    public ChatBattery(ChatBatteryRepository repo) {
        this.repo = repo;
    }

    public record Status(int level, int reserve, int earned, int qualifyingDays, long resetInSeconds) {}

    public Status status(String user) {
        var now = ZonedDateTime.now(ZONE);
        var day = now.toLocalDate();
        var balance = repo.balance(user, day);
        return new Status(balance.level(), balance.reserve(), balance.earned(), repo.qualifyingDays(user, day),
                day.plusDays(1).atStartOfDay(ZONE).toEpochSecond() - now.toEpochSecond());
    }

    public Status recharge(String user) {
        repo.transfer(user, LocalDate.now(ZONE));
        return status(user);
    }

    public static int turnCost(PlanConversation.Answer answer) {
        return switch (answer.topic()) {
            case "draft" -> DRAFT;
            case "edit" -> EDIT;
            default -> CHAT;
        };
    }

    static ApiException insufficient(int cost) {
        return new ApiException(HttpStatus.TOO_MANY_REQUESTS,
                "伙伴手机电量不足，这次需要 " + cost + "%。可以使用备用电量，或等到北京时间零点。");
    }

    public <T> T call(String user, int minimum, IntFunction<T> action, ToIntFunction<T> cost) {
        var day = LocalDate.now(ZONE);
        String key = UUID.randomUUID().toString();
        if (!repo.begin(user, day, key, minimum)) {
            if (repo.balance(user, day).level() < minimum) throw insufficient(minimum);
            throw new ApiException(HttpStatus.CONFLICT, "伙伴还在回复上一条消息，请稍后再试。");
        }
        boolean finished = false;
        try {
            int level = repo.balance(user, day).level();
            T result = action.apply(level);
            int amount = cost.applyAsInt(result);
            if (amount > level) throw insufficient(amount);
            finished = repo.finish(user, day, key, amount);
            if (!finished) throw new ApiException(HttpStatus.CONFLICT, "本次请求已失效，请刷新电量后重试。");
            return result;
        } finally {
            if (!finished) repo.finish(user, day, key, 0);
        }
    }

    static String phone(int level) {
        return "\n你的手机本轮回复前还有 " + level + "% 电量（北京时间零点充满）。"
                + "手机电量独立于心情、健康、饱食度。仅在用户问起或电量很低时自然提及，不催促运动，不指责用户。"
                + "不要声称已经充电。"
                + (level < DRAFT ? "现在电量不足以生成或重新生成计划，不要输出 draft，用户要求生成时只返回一个 JSON 对象，topic 为 needDraftPower。" : "")
                + (level < EDIT ? "也不能修改草稿，要求修改时只返回 topic 为 needEditPower 的 JSON 对象。" : "") + "\n";
    }
}
