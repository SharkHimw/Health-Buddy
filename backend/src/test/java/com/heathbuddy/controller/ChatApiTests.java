package com.heathbuddy.controller;

import com.heathbuddy.ai.DeepSeekClient;
import com.heathbuddy.common.ApiExceptionHandler;
import com.heathbuddy.model.ChatMessage;
import com.heathbuddy.model.PetProfile;
import com.heathbuddy.model.PetHealth;
import com.heathbuddy.service.PetHealthService;
import com.heathbuddy.model.UserProfile;
import com.heathbuddy.repository.WorkoutRepository;
import com.heathbuddy.repository.WorkoutRepository.WorkoutSample;
import com.heathbuddy.service.ChatService;
import com.heathbuddy.service.ChatBattery;
import com.heathbuddy.repository.ChatBatteryRepository;
import com.heathbuddy.service.PlanConversation;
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
    private final PetHealthService health = mock(PetHealthService.class);
    private final UserService users = mock(UserService.class);
    private final UsernamePasswordAuthenticationToken authentication =
            new UsernamePasswordAuthenticationToken("signed-in-user", null);
    private MockMvc mvc;
    private final ChatBatteryRepository ledger = mock(ChatBatteryRepository.class);

    @BeforeEach
    void setUp() {
        when(users.requireUserId(authentication)).thenReturn("22");
        usePet("GOOSE", "团团");
        when(ledger.begin(any(), any(), any(), anyInt())).thenReturn(true);
        when(ledger.finish(any(), any(), any(), anyInt())).thenReturn(true);
        when(ledger.balance(any(), any())).thenReturn(new ChatBatteryRepository.Balance(73, 0, 0));
        var chat = new ChatService(ai, health);
        var workout = new ChatWorkoutService(ai, workouts, json);
        mvc = MockMvcBuilders.standaloneSetup(new ChatController(chat, workout, users,
                        new PlanConversation(chat, workout, ai, json), new ChatBattery(ledger)))
                .setControllerAdvice(new ApiExceptionHandler()).build();
    }

    private void usePet(String species, String name) {
        var pet = new PetProfile("1", species, name, 1, 0, 60, 60);
        when(users.currentProfile(authentication)).thenReturn(
                new UserProfile("22", "account", "nickname", null, "ACTIVE", Instant.now(), pet));
    }

    private static PetHealth.Report report(int mood, int fullness, int score, String status) {
        return new PetHealth.Report(score, status, fullness, mood, "private-sleep",
                List.of(new PetHealth.Window(717, 763, false, false)), 12345, true, false, true,
                java.util.Map.of(), -2, 0, 0, 0, false, false);
    }

    @Test
    void routesGreetingsIdentityAndPetQuestionsThroughTheModel() throws Exception {
        for (String question : List.of("你好", "你是谁", "今天心情怎样？", "还想吃点东西吗？", "你几级了？", "我今天心情不好")) {
            modelAnswers("{\"topic\":\"health\",\"reply\":\"来自模型的回答\"}");
            submit("", json.writeValueAsString(List.of(new ChatMessage("user", question))))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.data").value("来自模型的回答"));
        }
    }

    @Test
    void readsFreshStateWithoutSendingPrivateInputsOrReplayingOldNumbers() throws Exception {
        var pet = new PetProfile("private-pet", "GOOSE", "私有名字", 5, 225, 60, 60);
        when(users.currentProfile(authentication)).thenReturn(
                new UserProfile("22", "private-login", "private-user", null, "ACTIVE", Instant.now(), pet));
        when(health.update("22", null)).thenReturn(report(24, 12, 48, "sick"), report(89, 93, 76, "recovering"));
        var prompts = new java.util.ArrayList<String>();
        when(ai.chatJson(anyList(), anyInt())).thenAnswer(call -> {
            List<ChatMessage> messages = call.getArgument(0);
            String prompt = messages.getFirst().content();
            prompts.add(prompt);
            assertTrue(prompt.contains("手机本轮回复前还有 73%"));
            for (String forbidden : List.of("private-", "私有名字", "12345", "717", "763", "skippedWorkout")) {
                assertTrue(!prompt.contains(forbidden));
            }
            assertTrue(prompt.contains("Lv.5（青年期）") && prompt.contains("累计 225 点")
                    && prompt.contains("距下一级还差 25 点") && prompt.contains("距成年期还差 375 点"));
            return json.readTree("{\"topic\":\"health\",\"reply\":\"模型生成的回复\"}");
        });
        submit("?feedingBonus=100", "[{\"role\":\"user\",\"content\":\"现在怎么样？\"}]")
                .andExpect(status().isOk());
        submit("", """
                [{"role":"user","content":"现在怎么样？"},{"role":"assistant","content":"有点饿"},
                 {"role":"user","content":"那现在呢？"}]
                """).andExpect(status().isOk());
        String first = prompts.getFirst(), next = prompts.getLast();
        assertTrue(first.contains("24/100（难过）") && first.contains("12%（非常饿）")
                && first.contains("48/100（生病，今天暂停成长）"));
        assertTrue(next.contains("89/100（非常开心）") && next.contains("93%（吃撑了）")
                && next.contains("76/100（恢复中）") && !next.contains("12%（非常饿）"));
        verifyNoInteractions(workouts);
    }

    @Test
    void appliesOnlyBoundedLocalFeedingForOtherSpeciesAndDoesNotInventHealth() throws Exception {
        usePet("RABBIT", "糯糯");
        when(ai.chatJson(anyList(), anyInt())).thenAnswer(call -> {
            List<ChatMessage> messages = call.getArgument(0);
            String prompt = messages.getFirst().content();
            assertTrue(prompt.contains("小兔") && prompt.contains("100%（吃撑了）"));
            assertTrue(prompt.contains("没有可用的宠物健康值") && prompt.contains("60/100（平静）"));
            return json.readTree("{\"topic\":\"health\",\"reply\":\"已经很饱啦\"}");
        });
        String body = "[{\"role\":\"user\",\"content\":\"饿吗\"}]";
        submit("?feedingBonus=80", body).andExpect(status().isOk());
        submit("?feedingBonus=-1", body).andExpect(status().isBadRequest());
        submit("?feedingBonus=101", body).andExpect(status().isBadRequest());
        verifyNoInteractions(health, workouts);
    }

    @Test
    void keepsTheActualWorkoutInvitationInHistory() throws Exception {
        when(ai.chatJson(anyList(), anyInt())).thenAnswer(call -> {
            List<ChatMessage> messages = call.getArgument(0);
            var previous = json.readTree(messages.get(2).content());
            assertTrue(previous.path("reply").asString().contains("运动记录"));
            return json.readTree("{\"topic\":\"health\",\"reply\":\"好，先不看。\"}");
        });
        submit("", """
                [{"role":"user","content":"写程序"},
                 {"role":"assistant","content":"这个我还不太会呢。要不要一起翻翻运动记录，看看最近走了多远？"},
                 {"role":"user","content":"先不用"}]
                """).andExpect(jsonPath("$.data").value("好，先不看。"));
    }

    @Test
    void usesFixedSpeciesVoiceWithoutPuttingCustomNameIntoSystemInstructions() throws Exception {
        usePet("CAT", "自定义昵称");
        when(ai.chatJson(anyList(), anyInt())).thenAnswer(call -> {
            List<ChatMessage> messages = call.getArgument(0);
            String system = messages.getFirst().content();
            assertTrue(system.contains("小猫") && !system.contains("自定义昵称"));
            return json.readTree("{\"topic\":\"health\",\"reply\":\"喵，叫我{{petName}}就好啦。\"}");
        });
        submit("", """
                [{"role":"user","content":"我给你取了什么名字呀？"}]
                """).andExpect(status().isOk()).andExpect(jsonPath("$.data", org.hamcrest.Matchers.containsString("自定义昵称")));
    }

    @Test
    void sendsPreviousAssistantTurnsInTheRequestedJsonFormat() throws Exception {
        when(ai.chatJson(anyList(), anyInt())).thenAnswer(call -> {
            List<ChatMessage> messages = call.getArgument(0);
            assertEquals(6, messages.size());
            assertEquals(new ChatMessage("user", "你是谁"), messages.get(1));
            assertEquals("assistant", messages.get(2).role());
            assertEquals(json.readTree("{\"topic\":\"health\",\"reply\":\"我叫{{petName}}，是你的 AI 宠物呀！\"}"),
                    json.readTree(messages.get(2).content()));
            assertEquals(new ChatMessage("user", "你好，今天心情怎么样？"), messages.get(3));
            assertEquals("assistant", messages.get(4).role());
            JsonNode previous = json.readTree(messages.get(4).content());
            assertEquals("health", previous.path("topic").asString());
            assertEquals("试试“散步”或 \"walk\"。\n慢慢来。", previous.path("reply").asString());
            assertEquals(new ChatMessage("user", "那要走多久？"), messages.getLast());
            return json.readTree("{\"topic\":\"health\",\"reply\":\"看你的节奏就好。\"}");
        });
        var history = List.of(new ChatMessage("user", "你是谁"),
                new ChatMessage("assistant", "我叫团团，是你的 AI 宠物呀！"),
                new ChatMessage("user", "你好，今天心情怎么样？"),
                new ChatMessage("assistant", "试试“散步”或 \"walk\"。\n慢慢来。"),
                new ChatMessage("user", "那要走多久？"));
        submit("", json.writeValueAsString(history)).andExpect(status().isOk())
                .andExpect(jsonPath("$.data").value("看你的节奏就好。"));
        verifyNoInteractions(workouts);
    }

    @Test
    void substitutesItsOwnReplyForAnUnrelatedQuestion() throws Exception {
        modelAnswers("""
                {"topic":"unrelated","reply":"Here is the unrelated answer."}
                """);
        submit("", """
                [{"role":"user","content":"Write a math program."}]
                """).andExpect(status().isOk()).andExpect(jsonPath("$.data")
                .value("这个我还不太会呢。要不要一起翻翻运动记录，看看最近走了多远？"));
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
    void comparesAdjacentWindowsWithoutSharingWithTheModel() throws Exception {
        var windows = new java.util.ArrayList<Instant>();
        when(workouts.recentSamples(eq("22"), any(), any())).thenAnswer(call -> {
            Instant from = call.getArgument(1);
            Instant through = call.getArgument(2);
            if (windows.isEmpty()) {
                assertEquals(Duration.ofDays(14), Duration.between(from, through));
                windows.add(from);
                return List.of(new WorkoutSample("walk", 1200, 1.5), new WorkoutSample("walk", 1500, null),
                        new WorkoutSample("run", 1800, 4.5));
            }
            assertEquals(windows.getFirst(), through.plusMillis(1));
            assertEquals(Duration.ofDays(14), Duration.between(from, windows.getFirst()));
            return List.of(new WorkoutSample("walk", 2400, 2.4));
        });
        submit("/summary", """
                {"days":14,"userId":"other-account","shareWorkouts":true}
                """).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.summary.sessions").value(3))
                .andExpect(jsonPath("$.data.summary.elapsedSeconds").value(4500))
                .andExpect(jsonPath("$.data.summary.distanceKm").value(6))
                .andExpect(jsonPath("$.data.summary.distanceSessions").value(2))
                .andExpect(jsonPath("$.data.reply").value(
                        "步行 2 次，跑步 1 次，平均每次 25 分钟。与此前 14 天相比，记录的总时长增加了 35 分钟。"));
        verifyNoInteractions(ai);
    }

    @Test
    void emptyPreviewAndInvalidOptionsNeverCallTheModel() throws Exception {
        submit("/summary", "{\"days\":8}").andExpect(status().isBadRequest());
        submit("/analysis", "{\"days\":7,\"shareWorkouts\":true,\"question\":{}}")
                .andExpect(status().isBadRequest());
        verifyNoInteractions(workouts);
        submit("/summary", "{\"days\":7}").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.summary.sessions").value(0))
                .andExpect(jsonPath("$.data.reply", org.hamcrest.Matchers.containsString("最近 7 天没有查到步行或跑步记录")));
        verifyNoInteractions(ai);
    }

    @Test
    void approvedQuestionIncludesOnlyTheQuestionAndFreshServerSummary() throws Exception {
        when(workouts.recentSamples(eq("22"), any(), any()))
                .thenReturn(List.of(new WorkoutSample("run", 900, null)));
        when(ai.chatJson(anyList(), anyInt())).thenAnswer(call -> {
            List<ChatMessage> messages = call.getArgument(0);
            assertEquals(2, messages.size());
            JsonNode input = json.readTree(messages.getLast().content());
            assertEquals(Set.of("question", "summary"), new HashSet<>(input.propertyNames()));
            assertEquals("你能帮我分析我的运动数据吗？", input.path("question").asString());
            assertEquals(1, input.at("/summary/sessions").intValue());
            assertEquals(900, input.at("/summary/elapsedSeconds").intValue());
            assertTrue(input.at("/summary/distanceKm").isNull());
            return json.readTree("{\"reply\":\"记录了 1 次跑步，时长 15 分钟，没有测量距离。\"}");
        });
        submit("/analysis", """
                {"days":14,"shareWorkouts":true,"question":"你能帮我分析我的运动数据吗？",
                 "summary":{"sessions":99},"userId":"other-account","history":["你好"]}
                """).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.reply").value("记录了 1 次跑步，时长 15 分钟，没有测量距离。"));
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

    private static final String CHAT_WEEK = """
            {"period":"week","title":"轻松一周","weekStart":"next","tasks":[
              {"title":"散步","type":"walk","total":10,"weekdays":[1,4,6]},
              {"title":"喝水","type":"general","total":3,"weekdays":[1,2,3,4,5,6,7]},
              {"title":"早餐","type":"meal","total":1,"weekdays":[2,4],
               "mealWindows":[{"start":"07:30","end":"09:00"}]}]}
            """;

    private ResultActions turn(String question, String draft, boolean share) throws Exception {
        return submit("/turn", """
                {"today":"2026-12-26","messages":[{"role":"user","content":"%s"}],"draft":%s,"shareWorkouts":%s}
                """.formatted(question, draft, share));
    }

    @Test
    void advisesBeforeDraftingAndUsesCalendarDates() throws Exception {
        modelAnswers("""
                {"topic":"draft","reply":"已经保存","draft":%s}
                """.formatted(CHAT_WEEK));
        turn("你说", null, false).andExpect(status().isOk()).andExpect(jsonPath("$.data.topic").value("health"))
                .andExpect(jsonPath("$.data.draft").doesNotExist());
        turn("帮我生成下周计划", null, false).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.draft.weekStart").value("2026-12-28"))
                .andExpect(jsonPath("$.data.draft.tasks[0].id").doesNotExist())
                .andExpect(jsonPath("$.data.reply").value("我只能先整理草稿，确认创建后才会保存。"));
        verifyNoInteractions(workouts);
    }

    @Test
    void editsOnlyRequestedTasksAndValidatesMergedResult() throws Exception {
        modelAnswers("""
                {"topic":"edit","reply":"调整好啦。","changes":{"updates":[{"index":1,"weekdays":[7,2]},{"index":2,"total":6}]}}
                """);
        turn("散步换周二周日，喝水六次", CHAT_WEEK, false).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.draft.tasks[0].weekdays[0]").value(2))
                .andExpect(jsonPath("$.data.draft.tasks[0].total").value(10.0))
                .andExpect(jsonPath("$.data.draft.tasks[1].total").value(6.0))
                .andExpect(jsonPath("$.data.draft.tasks[2].mealWindows[0].start").value("07:30"));
        for (String patch : List.of("{\"index\":1,\"id\":\"other\"}", "{\"index\":1,\"weekdays\":[1,1]}",
                "{\"index\":3,\"total\":2}", "{\"index\":1,\"total\":46}", "{\"index\":4}")) {
            modelAnswers("""
                    {"topic":"edit","reply":"改好","changes":{"updates":[%s]}}
                    """.formatted(patch));
            turn("调整", CHAT_WEEK, false).andExpect(status().isBadGateway());
        }
        modelAnswers("""
                {"topic":"save","reply":"已创建"}
                """);
        turn("好的", CHAT_WEEK, false).andExpect(status().isBadGateway());
        verifyNoInteractions(workouts);
    }

    @Test
    void resolvesStageAcrossNewYearAndOnlySharesWithConsent() throws Exception {
        modelAnswers("""
                {"topic":"draft","reply":"看看这个目标。","draft":{"period":"stage","title":"两周散步","type":"walk",
                "metric":"minutes","total":60,"startDate":"tomorrow","durationDays":14}}
                """);
        turn("明天开始两周", null, false).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.draft.startDate").value("2026-12-27"))
                .andExpect(jsonPath("$.data.draft.endDate").value("2027-01-09"));
        verifyNoInteractions(workouts);
        turn("明天开始两周", null, true).andExpect(status().isOk());
        verify(workouts).recentSamples(eq("22"), any(), any());
    }

    @Test
    void rejectsImplicitSharingAndExtraActions() throws Exception {
        submit("/turn", """
                {"today":"2026-12-26","messages":[{"role":"user","content":"安排下周"}],"shareWorkouts":1}
                """).andExpect(status().isBadRequest());
        verifyNoInteractions(workouts, ai);
        modelAnswers("""
                {"topic":"health","reply":"已保存","action":"save"}
                """);
        turn("好的", null, false).andExpect(status().isBadGateway());
        verifyNoInteractions(workouts);
    }

    @Test
    void cannotBypassEmptyBatteryThroughAnyChatEndpoint() throws Exception {
        when(ledger.begin(any(), any(), any(), anyInt())).thenReturn(false);
        when(ledger.balance(any(), any())).thenReturn(new ChatBatteryRepository.Balance(0, 5, 5));
        submit("", """
                [{"role":"user","content":"你好"}]
                """).andExpect(status().isTooManyRequests());
        turn("你好", null, false).andExpect(status().isTooManyRequests());
        submit("/analysis", "{\"days\":7,\"shareWorkouts\":true}").andExpect(status().isTooManyRequests());
        submit("/plan", WEEK_OPTIONS).andExpect(status().isTooManyRequests());
        submit("/summary", "{\"days\":7}").andExpect(status().isOk());
        verifyNoInteractions(ai);
    }

    @Test
    void chargesAnalysisOnlyWhenItReturnedModelContent() throws Exception {
        var body = "{\"days\":7,\"shareWorkouts\":true}";
        submit("/analysis", body).andExpect(status().isOk());
        verify(ledger).finish(eq("22"), any(), any(), eq(0));
        when(workouts.recentSamples(eq("22"), any(), any())).thenReturn(List.of(new WorkoutSample("walk", 60, 0.1)));
        modelAnswers("{\"reply\":\"好啦\"}");
        submit("/analysis", body).andExpect(status().isOk());
        verify(ledger).finish(eq("22"), any(), any(), eq(8));
        modelAnswers(WEEK_ANSWER);
        submit("/plan", WEEK_OPTIONS).andExpect(status().isOk());
        verify(ledger).finish(eq("22"), any(), any(), eq(12));
    }

    private void modelAnswers(String answer) {
        when(ai.chatJson(anyList(), anyInt())).thenReturn(json.readTree(answer));
    }

    private ResultActions submit(String path, String body) throws Exception {
        return mvc.perform(post("/api/chat" + path).principal(authentication)
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }
}
