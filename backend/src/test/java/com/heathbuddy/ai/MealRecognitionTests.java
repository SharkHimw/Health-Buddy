package com.heathbuddy.ai;

import com.heathbuddy.common.ApiExceptionHandler;
import com.heathbuddy.controller.MealController;
import com.heathbuddy.service.MealRecognitionService;
import com.heathbuddy.service.MealService;
import com.heathbuddy.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import tools.jackson.databind.json.JsonMapper;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.Base64;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class MealRecognitionTests {
    private final DeepSeekClient ai = mock(DeepSeekClient.class);
    private final MealService meals = mock(MealService.class);
    private final UserService users = mock(UserService.class);
    private final JsonMapper json = new JsonMapper();
    private final UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken("user", null);
    private MockMvc mvc;
    private byte[] image;

    @BeforeEach
    void setup() throws Exception {
        mvc = MockMvcBuilders.standaloneSetup(new MealController(meals, users, new MealRecognitionService(ai)))
                .setControllerAdvice(new ApiExceptionHandler()).build();
        image = png(80, 60);
    }

    private byte[] png(int width, int height) throws Exception {
        var bytes = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB), "png", bytes);
        return bytes.toByteArray();
    }

    private ResultActions upload(byte[] bytes, String consent) throws Exception {
        var file = new MockMultipartFile("file", "private-file-name.png", "image/png", bytes);
        var request = multipart("/api/meals/recognize").file(file).principal(auth);
        if (consent != null) request.param("sharePhoto", consent);
        return mvc.perform(request);
    }

    @Test
    void validatesPhotoAndAuthorizationBeforeSending() throws Exception {
        upload(image, null).andExpect(status().isBadRequest());
        upload(image, "false").andExpect(status().isBadRequest());
        upload(new byte[0], "true").andExpect(status().isBadRequest());
        upload("not an image".getBytes(), "true").andExpect(status().isBadRequest());
        upload(new byte[3 * 1024 * 1024 + 1], "true").andExpect(status().isBadRequest());
        upload(png(2049, 2), "true").andExpect(status().isBadRequest());
        verifyNoInteractions(ai, meals);
    }

    @Test
    void sendsInlinePixelsAndSumsFoodWithoutSaving() throws Exception {
        when(ai.imageJson(anyString(), any())).thenAnswer(call -> {
            var messages = DeepSeekClient.imageMessages(call.getArgument(0), call.getArgument(1));
            var payload = json.readTree(json.writeValueAsString(messages));
            assertEquals("image_url", payload.at("/1/content/1/type").asString());
            String url = payload.at("/1/content/1/image_url/url").asString();
            assertTrue(url.startsWith("data:image/jpeg;base64,"));
            assertFalse(payload.toString().contains("private-file-name"));
            var jpeg = Base64.getDecoder().decode(url.substring(url.indexOf(',') + 1));
            assertEquals(80, ImageIO.read(new ByteArrayInputStream(jpeg)).getWidth());
            return json.readTree("""
                    {"status":"food","items":[{"name":"米饭","portion":"半碗","calories":120},
                    {"name":"鸡蛋","portion":"1个","calories":75}],"estimatedCalories":999}
                    """);
        });
        upload(image, "true").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("food"))
                .andExpect(jsonPath("$.data.items[1].name").value("鸡蛋"))
                .andExpect(jsonPath("$.data.estimatedCalories").value(195));
        verify(users).requireUserId(auth);
        verifyNoInteractions(meals);
    }

    @Test
    void rejectsFoodSuggestionsForNonFoodOrUncertainImages() throws Exception {
        for (String status : List.of("not_food", "uncertain")) {
            when(ai.imageJson(anyString(), any())).thenReturn(json.readTree("""
                    {"status":"%s","items":[{"name":"误识别","portion":"1个","calories":100}]}
                    """.formatted(status)));
            upload(image, "true").andExpect(status().isOk())
                    .andExpect(content().json("""
                            {"data":{"status":"%s","items":[],"estimatedCalories":null}}
                            """.formatted(status)));
        }
        verifyNoInteractions(meals);
    }

    @Test
    void neverTreatsUnknownEnergyAsZero() throws Exception {
        when(ai.imageJson(anyString(), any())).thenReturn(json.readTree("""
                {"status":"food","items":[{"name":"菜","portion":"1盘","calories":null},
                {"name":"米饭","portion":"1碗","calories":200}]}
                """));
        upload(image, "true").andExpect(status().isOk())
                .andExpect(content().json("{\"data\":{\"estimatedCalories\":null}}"));
    }

    @Test
    void rejectsMalformedModelAnswers() throws Exception {
        for (String items : List.of("[]", "[{}]", "[{\"name\":\"果汁\",\"portion\":\"1杯\",\"calories\":-1}]",
                "[{\"name\":\"饼干\",\"portion\":\"1包\",\"calories\":\"90\"}]")) {
            when(ai.imageJson(anyString(), any())).thenReturn(json.readTree("{\"status\":\"food\",\"items\":" + items + "}"));
            upload(image, "true").andExpect(status().isBadGateway());
        }
        verifyNoInteractions(meals);
    }
}
