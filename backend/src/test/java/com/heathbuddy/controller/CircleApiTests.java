package com.heathbuddy.controller;

import com.heathbuddy.common.ApiExceptionHandler;
import com.heathbuddy.service.CircleService;
import com.heathbuddy.service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class CircleApiTests {
    @Test void routesBindToAuthenticatedAccountAndAcceptTypedBodies() throws Exception {
        var users = mock(UserService.class);
        var circles = mock(CircleService.class);
        when(users.requireUserId(nullable(Authentication.class))).thenReturn("7");
        when(circles.state("7")).thenReturn(new CircleService.State("2026-12-28",List.of(),null));
        var mvc = MockMvcBuilders.standaloneSetup(new CircleController(circles,users))
                .setControllerAdvice(new ApiExceptionHandler()).build();
        mvc.perform(get("/api/circles")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.groups").isArray()).andExpect(jsonPath("$.data.today").value("2026-12-28"));
        mvc.perform(get("/api/circles/discover").param("q","晚风")).andExpect(status().isOk());
        verify(circles).discover("7","晚风");
        mvc.perform(post("/api/circles").contentType(MediaType.APPLICATION_JSON).content("""
                {"name":"晚风","kind":"兴趣","intro":"","metric":"km","goal":20,"listed":true}
                """)).andExpect(status().isOk());
        verify(circles).create("7",new CircleService.Settings("晚风","兴趣","","km",20,true));
        mvc.perform(put("/api/circles/one/members/two/cheer")
                .contentType(MediaType.APPLICATION_JSON).content("{\"on\":true}")).andExpect(status().isOk());
        verify(circles).react("7","one","two","cheer",true);
        mvc.perform(put("/api/circles/one/privacy")
                .contentType(MediaType.APPLICATION_JSON).content("{\"days\":false,\"km\":true}")).andExpect(status().isOk());
        verify(circles).privacy("7","one",new CircleService.Privacy(false,true));
        mvc.perform(delete("/api/circles/one/members/two")).andExpect(status().isOk());
        verify(circles).remove("7","one","two");
    }
}
