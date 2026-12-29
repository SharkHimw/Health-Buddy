package com.heathbuddy.service;

import com.heathbuddy.common.ApiException;
import com.heathbuddy.model.TaskPlan;
import com.heathbuddy.repository.ChatBatteryRepository;
import com.heathbuddy.repository.ChatBatteryRepository.Balance;
import com.heathbuddy.repository.PlanRepository.Scheduled;
import com.heathbuddy.repository.WorkoutRepository.Completed;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ChatBatteryTests {
    private final ChatBatteryRepository repo = mock(ChatBatteryRepository.class);
    private final ChatBattery phone = new ChatBattery(repo);

    @Test void refusesConcurrentAndEmptyWithoutCallingAi() {
        when(repo.balance(eq("one"), any())).thenReturn(new Balance(3, 5, 5), new Balance(8, 0, 0));
        var empty = assertThrows(ApiException.class, () -> phone.call("one", 4, level -> fail(), r -> 4));
        assertEquals(429, empty.status().value());
        var busy = assertThrows(ApiException.class, () -> phone.call("one", 4, level -> fail(), r -> 4));
        assertEquals(409, busy.status().value());
        verify(repo, never()).finish(any(), any(), any(), anyInt());
    }

    @Test void releasesFailedAndUnaffordableTurnsWithoutSpending() {
        when(repo.begin(eq("one"), any(), any(), eq(4))).thenReturn(true);
        when(repo.balance(any(), any())).thenReturn(new Balance(7, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> phone.call("one", 4, level -> {
            throw new IllegalArgumentException("malformed");
        }, r -> 4));
        var rejected = assertThrows(ApiException.class, () -> phone.call("one", 4,
                level -> new PlanConversation.Answer("draft", "", null, null), ChatBattery::turnCost));
        assertEquals(429, rejected.status().value());
        verify(repo, times(2)).finish(eq("one"), any(), any(), eq(0));
        verify(repo, never()).finish(any(), any(), any(), intThat(cost -> cost > 0));
    }

    @Test void chargesExactlyOncePerValidatedResult() {
        when(repo.begin(any(), any(), any(), eq(4))).thenReturn(true);
        when(repo.finish(any(), any(), any(), anyInt())).thenReturn(true);
        when(repo.balance(any(), any())).thenReturn(new Balance(38, 0, 0));
        for (var topic : List.of("health", "ask", "edit", "draft")) {
            phone.call("one", 4, level -> {
                assertEquals(38, level);
                return new PlanConversation.Answer(topic, "ok", null, null);
            }, ChatBattery::turnCost);
        }
        verify(repo, times(2)).finish(eq("one"), any(), any(), eq(4));
        verify(repo).finish(eq("one"), any(), any(), eq(5));
        verify(repo).finish(eq("one"), any(), any(), eq(12));
    }

    @Test void checksOnlyScheduledActivityAndRequiresEveryTargetAfterCreation() {
        var monday = LocalDate.of(2026, 12, 28);
        var start = Instant.parse("2026-12-28T01:00:00Z");
        var tasks = List.of(
                new TaskPlan.Arrangement("1", "步行", "walk", 10d, "minutes", null, List.of(1), null),
                new TaskPlan.Arrangement("2", "跑步", "run", 1.2, "distance", null, List.of(1), null),
                new TaskPlan.Arrangement("3", "其他", "general", 2d, "minutes", null, List.of(1, 2), null));
        var plan = new TaskPlan("p", "一周", "week", monday, null, null,
                new TaskPlan.Details(null, null, null, null, null, tasks), 1);
        var schedule = List.of(new Scheduled(plan, start));
        var walk = new Completed(start, "walk", 300, 1.5);
        var run = new Completed(start, "run", 800, 1.2);
        var early = new Completed(start.minusSeconds(1), "walk", 300, 0.5);
        assertFalse(WorkoutCharge.achieved(schedule, List.of(early, walk, run), 1));
        assertFalse(WorkoutCharge.achieved(schedule, List.of(walk, walk), 1));
        assertFalse(WorkoutCharge.achieved(schedule, List.of(walk, walk, run), 2));
        assertTrue(WorkoutCharge.achieved(schedule, List.of(walk, walk, run), 1));
        assertFalse(WorkoutCharge.achieved(List.of(), List.of(walk, run), 1));
    }
}
