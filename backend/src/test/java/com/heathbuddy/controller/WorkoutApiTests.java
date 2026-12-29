package com.heathbuddy.controller;

import com.heathbuddy.common.ApiExceptionHandler;
import com.heathbuddy.model.PetGrowth;
import com.heathbuddy.model.WorkoutRecord;
import com.heathbuddy.model.WorkoutRequest;
import com.heathbuddy.model.WorkoutRoute;
import com.heathbuddy.repository.WorkoutRepository;
import com.heathbuddy.service.UserService;
import com.heathbuddy.service.WorkoutService;
import com.heathbuddy.service.WorkoutCharge;
import com.heathbuddy.service.PetHealthService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.nullable;
import org.springframework.security.core.Authentication;

import java.time.Instant;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Optional;

class WorkoutApiTests {
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        UserService users = mock(UserService.class);
        when(users.requireUserId(nullable(Authentication.class))).thenReturn("1");
        var repository = mock(WorkoutRepository.class);
        var records = new LinkedHashMap<String, WorkoutRecord>();
        var routes = new LinkedHashMap<String, WorkoutRoute>();
        when(repository.route(eq("1"), anyString())).thenAnswer(call ->
                Optional.ofNullable(routes.get(call.getArgument(1, String.class))));
        when(repository.insert(eq("1"), any(WorkoutRequest.class))).thenAnswer(call -> {
            WorkoutRequest request = call.getArgument(1);
            if (request.route() != null) routes.putIfAbsent(request.id(), request.route());
            return Optional.of(records.computeIfAbsent(request.id(), id -> new WorkoutRecord(id, request.type(),
                    "run".equals(request.type()) ? "跑步" : "步行", request.startedAt(), request.at(),
                    request.elapsedSeconds().intValue(), request.distanceKm(), request.estimatedCalories(), Instant.now(),
                    null, null, request.route() != null)));
        });
        when(repository.list(eq("1"), nullable(String.class))).thenAnswer(call -> {
            String type = call.getArgument(1);
            return records.values().stream().filter(record -> type == null || type.equals(record.type()))
                    .sorted(Comparator.comparing(WorkoutRecord::startedAt).reversed()).toList();
        });
        when(repository.lockPet("1")).thenReturn("2026-11-17");
        when(repository.growthDays("1")).thenAnswer(call -> records.values().stream()
                .collect(java.util.stream.Collectors.groupingBy(
                        record -> record.startedAt().atOffset(PetGrowth.ZONE).toLocalDate().toString(),
                        java.util.TreeMap::new, java.util.stream.Collectors.summingLong(WorkoutRecord::elapsedSeconds)))
                .entrySet().stream().map(day -> PetGrowth.Day.of(day.getKey(), day.getValue())).toList());
        doAnswer(call -> { records.remove(call.getArgument(1, String.class)); return null; })
                .when(repository).remove(eq("1"), anyString());
        mvc = MockMvcBuilders.standaloneSetup(new WorkoutController(new WorkoutService(repository, mock(PetHealthService.class), mock(WorkoutCharge.class)), users))
                .setControllerAdvice(new ApiExceptionHandler()).build();
    }

    private String record(String id, String type, String startedAt) {
        return """
                {"id":"%s","type":"%s","startedAt":"%s","at":"%s",
                 "elapsedSeconds":120,"distanceKm":null,"estimatedCalories":null}
                """.formatted(id, type, startedAt, startedAt);
    }

    private void upload(String body) throws Exception {
        mvc.perform(post("/api/workouts").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk()).andExpect(jsonPath("$.code").value(200));
    }

    @Test
    void acceptsBothActivitiesAndReturnsServerGeneratedFieldsInNewestFirstOrder() throws Exception {
        upload(record("walk-1", "walk", "2026-11-18T01:00:00Z"));
        upload(record("run-1", "run", "2026-11-18T02:00:00Z"));
        mvc.perform(get("/api/workouts"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.length()").value(2))
                .andExpect(jsonPath("$.data[0].id").value("run-1"))
                .andExpect(jsonPath("$.data[0].label").value("跑步"))
                .andExpect(jsonPath("$.data[0].receivedAt").isNotEmpty())
                .andExpect(jsonPath("$.data[0].distanceKm").doesNotExist())
                .andExpect(jsonPath("$.data[1].label").value("步行"));
    }

    @Test
    void loadsCoordinatesOnlyOnDetailRequest() throws Exception {
        String body = record("tracked", "walk", "2026-11-18T01:00:00Z")
                .replace("\"distanceKm\":null", """
                        "route":{"online":true,"points":[{"lat":30.1,"lng":120.1,"newSegment":true}]}
                        """);
        upload(body);
        mvc.perform(get("/api/workouts")).andExpect(jsonPath("$.data[0].hasRoute").value(true))
                .andExpect(jsonPath("$.data[0].route").doesNotExist());
        mvc.perform(get("/api/workouts/route").param("id", "tracked"))
                .andExpect(jsonPath("$.data.points[0].lat").value(30.1))
                .andExpect(jsonPath("$.data.points[0].newSegment").value(true));
        mvc.perform(get("/api/workouts/route").param("id", "missing")).andExpect(status().isNotFound());
        for (String invalid : new String[]{body.replace("30.1", "100"), body.replace("120.1", "-200"),
                body.replace("true", "false"), body.replace("30.1", "null")}) {
            mvc.perform(post("/api/workouts").contentType(MediaType.APPLICATION_JSON).content(invalid))
                    .andExpect(status().isBadRequest());
        }
    }

    @Test
    void filtersByActivity() throws Exception {
        upload(record("walk", "walk", "2026-11-18T01:00:00Z"));
        upload(record("run", "run", "2026-11-18T02:00:00Z"));
        mvc.perform(get("/api/workouts").param("type", "walk"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].type").value("walk"));
    }

    @Test
    void retryDoesNotDuplicateARecord() throws Exception {
        String body = record("same-id", "run", "2026-11-18T01:00:00Z");
        upload(body);
        upload(body);
        mvc.perform(get("/api/workouts")).andExpect(jsonPath("$.data.length()").value(1));
    }

    @Test
    void settlesOnceAcrossActivitiesAndRecomputesAfterDeletion() throws Exception {
        upload(record("walk", "walk", "2026-11-18T15:00:00Z"));
        String run = record("run", "run", "2026-11-18T15:30:00Z").replace("120", "180");
        mvc.perform(post("/api/workouts").contentType(MediaType.APPLICATION_JSON).content(run))
                .andExpect(jsonPath("$.data.growth.activity").value(3))
                .andExpect(jsonPath("$.data.growth.bonus").value(10))
                .andExpect(jsonPath("$.data.growth.total").value(15));
        mvc.perform(post("/api/workouts").contentType(MediaType.APPLICATION_JSON).content(run))
                .andExpect(jsonPath("$.data.growth.activity").value(0))
                .andExpect(jsonPath("$.data.growth.bonus").value(0));
        upload(record("late", "walk", "2026-11-18T16:00:00Z"));
        mvc.perform(get("/api/workouts/growth"))
                .andExpect(jsonPath("$.data.total").value(17))
                .andExpect(jsonPath("$.data.days[1].date").value("2026-11-19"));
        mvc.perform(delete("/api/workouts").param("id", "run")).andExpect(status().isOk());
        mvc.perform(get("/api/workouts/growth"))
                .andExpect(jsonPath("$.data.total").value(4))
                .andExpect(jsonPath("$.data.days[0].bonus").value(0));
    }

    @Test
    void acceptsMeasuredDistanceAndCalories() throws Exception {
        String body = record("measured", "run", "2026-11-18T01:00:00Z")
                .replace("\"distanceKm\":null", "\"distanceKm\":1.25")
                .replace("\"estimatedCalories\":null", "\"estimatedCalories\":87");
        mvc.perform(post("/api/workouts").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.distanceKm").value(1.25))
                .andExpect(jsonPath("$.data.estimatedCalories").value(87));
    }

    @Test
    void rejectsInvalidRecordsWithoutSavingThem() throws Exception {
        String valid = record("valid", "run", "2026-11-18T01:00:00Z");
        for (String body : new String[]{
                valid.replace("\"run\"", "\"bike\""), valid.replace("\"valid\"", "\" \""),
                valid.replace("\"elapsedSeconds\":120", "\"elapsedSeconds\":0"),
                valid.replace("\"elapsedSeconds\":120", "\"elapsedSeconds\":-1"),
                valid.replace("\"elapsedSeconds\":120", "\"elapsedSeconds\":1.5"),
                valid.replace("\"distanceKm\":null", "\"distanceKm\":-1"),
                valid.replace("\"estimatedCalories\":null", "\"estimatedCalories\":-1"),
                valid.replace("2026-11-18T01:00:00Z", "not-a-date"),
                "{}", "null"
        }) {
            mvc.perform(post("/api/workouts").contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value(400));
        }
        mvc.perform(get("/api/workouts")).andExpect(jsonPath("$.data.length()").value(0));
    }

    @Test
    void returnsEmptyListAndRejectsInvalidFilterOrJson() throws Exception {
        mvc.perform(get("/api/workouts")).andExpect(jsonPath("$.data").isEmpty());
        mvc.perform(get("/api/workouts").param("type", "bike")).andExpect(status().isBadRequest());
        mvc.perform(post("/api/workouts").contentType(MediaType.APPLICATION_JSON).content("{broken"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value(400));
    }
}
