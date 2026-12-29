package com.heathbuddy.controller;

import com.heathbuddy.common.ApiExceptionHandler;
import com.heathbuddy.service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class WorkoutPlannerApiTests {
    @Test void returnsBothPlansAndRejectsOverlaps() throws Exception {
        var users = mock(UserService.class);
        var mvc = MockMvcBuilders.standaloneSetup(new WorkoutPlannerController(users))
                .setControllerAdvice(new ApiExceptionHandler()).build();
        var body = """
                {"now":700,"target":45,"minimum":15,"maximum":30,
                 "windows":[{"start":750,"end":800,"preference":3},
                            {"start":900,"end":920,"preference":5}],
                 "occupied":[{"start":775,"end":805}]}
                """;
        var path = "/api/plans/recommendation";
        mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.optimal.minutes").value(45))
                .andExpect(jsonPath("$.data.optimal.sessions[0].end").value(775))
                .andExpect(jsonPath("$.data.greedy.score").value(35));
        verify(users).requireUserId(null);
        mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(body.replace("900", "780")))
                .andExpect(status().isBadRequest());
    }
}
