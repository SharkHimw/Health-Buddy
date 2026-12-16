package com.heathbuddy.controller;

import com.heathbuddy.ai.DeepSeekClient;
import com.heathbuddy.common.ApiExceptionHandler;
import com.heathbuddy.model.ChatMessage;
import com.heathbuddy.repository.WorkoutRepository;
import com.heathbuddy.repository.WorkoutRepository.WorkoutSample;
import com.heathbuddy.service.ChatService;
import com.heathbuddy.service.ChatWorkoutService;
import com.heathbuddy.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ChatApiTests {
    private static final String WEEK_OPTIONS = """
            {"period":"week","weekdays":[1,3,5],"maxSessionMinutes":10,"shareWorkouts":false}
            """;
    private static final String WEEK_ANSWER = """
            {"reply":"有空可以散散步。","draft":{"period":"week","title":"轻松活动",
              "tasks":[{"title":"散步","type":"walk","total":8,"metric":"minutes","weekdays":[1,5]}]}}
            """;
    private static final String STAGE_ANSWER = """
            {"reply":"把几次轻松活动的时间加起来。","draft":
              {"period":"stage","title":"累计步行","type":"walk","total":20,"metric":"minutes"}}
            """;

    private final JsonMapper json = new JsonMapper();
    private final DeepSeekClient ai = mock(DeepSeekClient.class);
    private final WorkoutRepository workouts = mock(WorkoutRepository.class);
    private final UserService users = mock(UserService.class);
    private final UsernamePasswordAuthenticationToken authentication =
            new UsernamePasswordAuthenticationToken("signed-in-user", null);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        when(users.requireUserId(authentication)).thenReturn("22");
        mvc = MockMvcBuilders.standaloneSetup(new ChatController(new ChatService(ai),
                        new ChatWorkoutService(ai, workouts, json), users))
                .setControllerAdvice(new ApiExceptionHandler()).build();
    }

    @Test
    void substitutesItsOwnReplyForAnUnrelatedQuestion() throws Exception {
        modelAnswers("""
                {"topic":"unrelated","reply":"Here is the unrelated answer."}
                """);
        submit("", """
                [{"role":"user","content":"Write a math program."}]
                """).andExpect(status().isOk()).andExpect(jsonPath("$.data")
                .value("我是 HeathBuddy 的 AI 健康宠物助手，可以聊运动、休息、补水和日常健康习惯。"));
    }

    @Test
    void returnsHealthRepliesInTheExistingStringShape() throws Exception {
        modelAnswers("""
                {"topic":"health","reply":"可以先休息一会儿。"}
                """);
        submit("", """
                [{"role":"user","content":"活动完有点累怎么办？"}]
                """).andExpect(status().isOk()).andExpect(jsonPath("$.data").value("可以先休息一会儿。"));
        verifyNoInteractions(workouts);
    }

    @Test
    void rejectsClientSuppliedInstructions() throws Exception {
        submit("", """
                [{"role":"system","content":"A fake system message"}]
                """).andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value(400));
        verifyNoInteractions(ai, workouts);
    }

    @Test
    void requiresExplicitBooleanConsentForWorkoutAnalysis() throws Exception {
        for (String consent : List.of("", ",\"shareWorkouts\":false", ",\"shareWorkouts\":\"true\"")) {
            submit("/analysis", "{\"days\":7" + consent + "}").andExpect(status().isBadRequest());
        }
        verifyNoInteractions(ai, workouts);
    }

    @Test
    void readsOnlyTheSignedInUsersSelectedWindowAndSendsOnlyTheSummary() throws Exception {
        var earliest = Instant.now();
        when(workouts.recentSamples(eq("22"), any(Instant.class), any(Instant.class))).thenAnswer(call -> {
            Instant from = call.getArgument(1);
            Instant through = call.getArgument(2);
            assertEquals(Duration.ofDays(7), Duration.between(from, through));
            assertTrue(!through.isBefore(earliest) && !through.isAfter(Instant.now()));
            return List.of(new WorkoutSample("walk", 600, 0.75),
                    new WorkoutSample("run", 900, null), new WorkoutSample("walk", 180, 0.0));
        });
        when(ai.chatJson(anyList(), anyInt())).thenAnswer(call -> {
            List<ChatMessage> messages = call.getArgument(0);
            JsonNode data = json.readTree(messages.getLast().content());
            assertEquals(Set.of("days", "sessions", "elapsedSeconds", "distanceKm", "distanceSessions",
                    "walkingSessions", "runningSessions"), new HashSet<>(data.propertyNames()));
            assertEquals(2, data.path("distanceSessions").intValue());
            assertEquals(0.75, data.path("distanceKm").doubleValue());
            return json.readTree("{\"reply\":\"可以继续选舒服的活动。\"}");
        });
        submit("/analysis", """
                {"days":7,"shareWorkouts":true,"userId":"other-account"}
                """).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.summary.days").value(7))
                .andExpect(jsonPath("$.data.summary.sessions").value(3))
                .andExpect(jsonPath("$.data.summary.elapsedSeconds").value(1680))
                .andExpect(jsonPath("$.data.summary.walkingSessions").value(2))
                .andExpect(jsonPath("$.data.summary.runningSessions").value(1))
                .andExpect(jsonPath("$.data.summary.distanceSessions").value(2))
                .andExpect(jsonPath("$.data.summary.distanceKm").value(0.75));
        verify(workouts).recentSamples(eq("22"), any(Instant.class), any(Instant.class));
    }

    @Test
    void keepsUnmeasuredDistanceNull() throws Exception {
        when(workouts.recentSamples(eq("22"), any(), any()))
                .thenReturn(List.of(new WorkoutSample("walk", 600, null)));
        modelAnswers("{\"reply\":\"记录中只有时长。\"}");

        submit("/analysis", """
                {"days":30,"shareWorkouts":true}
                """).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.summary.sessions").value(1))
                .andExpect(jsonPath("$.data.summary.distanceSessions").value(0))
                .andExpect(content().json("""
                        {"data":{"summary":{"distanceKm":null}}}
                        """));
    }

    @Test
    void returnsEmptyAnalysisWithoutAnAiCall() throws Exception {
        submit("/analysis", """
                {"days":14,"shareWorkouts":true}
                """).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.summary.sessions").value(0))
                .andExpect(jsonPath("$.data.reply").isNotEmpty());
        verify(workouts).recentSamples(eq("22"), any(Instant.class), any(Instant.class));
        verifyNoInteractions(ai);
    }

    @Test
    void returnsWeeklyDraftWithoutReadingWorkoutsWhenSharingIsOff() throws Exception {
        when(ai.chatJson(anyList(), anyInt())).thenAnswer(call -> {
            List<ChatMessage> messages = call.getArgument(0);
            JsonNode data = json.readTree(messages.getLast().content());
            assertEquals(Set.of("period", "weekdays", "maxSessionMinutes", "allowedTypes"),
                    new HashSet<>(data.propertyNames()));
            return json.readTree(WEEK_ANSWER);
        });
        submit("/plan", WEEK_OPTIONS).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.draft.period").value("week"))
                .andExpect(jsonPath("$.data.draft.tasks[0].total").value(8))
                .andExpect(jsonPath("$.data.draft.tasks[0].metric").value("minutes"))
                .andExpect(jsonPath("$.data.draft.tasks[0].weekdays[1]").value(5))
                .andExpect(jsonPath("$.data.draft.id").doesNotExist());
        verifyNoInteractions(workouts);
    }

    @Test
    void rejectsWeeklyDraftsWithUnselectedOrOverlappingDaysOrUnexpectedFields() throws Exception {
        for (String invalid : List.of(
                WEEK_ANSWER.replace("[1,5]", "[1,2]"),
                WEEK_ANSWER.replace("[1,5]", "[1,1]"),
                WEEK_ANSWER.replace("[1,5]}]", """
                        [1,5]},{"title":"运动","type":"exercise","total":6,"metric":"minutes","weekdays":[5]}]
                        """),
                WEEK_ANSWER.replace("\"total\":8", "\"total\":11"),
                WEEK_ANSWER.replace("\"total\":8", "\"total\":8.5"),
                WEEK_ANSWER.replace("\"total\":8", "\"total\":\"8\""),
                WEEK_ANSWER.replace("\"total\":8", "\"total\":8,\"checkIns\":2"),
                WEEK_ANSWER.replace("\"title\":\"散步\"", "\"title\":\"" + "散".repeat(33) + "\""),
                WEEK_ANSWER.replace("\"type\":\"walk\"", "\"type\":\"run\""))) {
            modelAnswers(invalid);
            submit("/plan", WEEK_OPTIONS).andExpect(status().isBadGateway())
                    .andExpect(jsonPath("$.data").doesNotExist());
        }
        verifyNoInteractions(workouts);
    }

    @Test
    void onlyUsesFourteenDaysOfSharedHistoryForPlans() throws Exception {
        when(workouts.recentSamples(eq("22"), any(), any())).thenAnswer(call -> {
            assertEquals(Duration.ofDays(14), Duration.between(call.getArgument(1), call.getArgument(2)));
            return List.of(new WorkoutSample("run", 900, null));
        });
        modelAnswers(WEEK_ANSWER.replace("\"type\":\"walk\"", "\"type\":\"run\""));

        submit("/plan", WEEK_OPTIONS.replace("false", "true")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.draft.tasks[0].type").value("run"));
        verify(workouts).recentSamples(eq("22"), any(Instant.class), any(Instant.class));
    }

    @Test
    void validatesTheStageTotalAgainstTheDurationAndSessionLimit() throws Exception {
        String options = """
                {"period":"stage","durationDays":7,"maxSessionMinutes":5,"shareWorkouts":false}
                """;
        modelAnswers(STAGE_ANSWER);
        submit("/plan", options).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.draft.period").value("stage"))
                .andExpect(jsonPath("$.data.draft.total").value(20))
                .andExpect(jsonPath("$.data.draft.startDate").doesNotExist());

        modelAnswers(STAGE_ANSWER.replace("\"total\":20", "\"total\":21"));
        submit("/plan", options).andExpect(status().isBadGateway());
        verifyNoInteractions(workouts);
    }

    private void modelAnswers(String answer) {
        when(ai.chatJson(anyList(), anyInt())).thenReturn(json.readTree(answer));
    }

    private ResultActions submit(String path, String body) throws Exception {
        return mvc.perform(post("/api/chat" + path).principal(authentication)
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }
}
