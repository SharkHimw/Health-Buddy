package com.heathbuddy.config;

import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.test.context.support.TestPropertySourceUtils;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import static org.junit.jupiter.api.Assertions.*;

class WebCorsConfigTests {
    private static class Registry extends CorsRegistry {
        CorsConfiguration api() { return getCorsConfigurations().get("/api/**"); }
    }

    private CorsConfiguration policy(String origin) {
        try (var context = new AnnotationConfigApplicationContext()) {
            TestPropertySourceUtils.addInlinedPropertiesToEnvironment(context, "app.android-origin=" + origin);
            context.register(WebCorsConfig.class);
            context.refresh();
            var registry = new Registry();
            context.getBean(WebCorsConfig.class).addCorsMappings(registry);
            return registry.api();
        }
    }

    @Test void onlyConfiguredAndroidOriginCanUseCredentialsAlongsideLocalDevelopment() {
        String phone = "https://device.example.ts.net:4173";
        var cors = policy(phone);
        assertEquals(phone, cors.checkOrigin(phone));
        assertEquals(Boolean.TRUE, cors.getAllowCredentials());
        assertEquals("http://localhost:5173", cors.checkOrigin("http://localhost:5173"));
        assertNull(cors.checkOrigin("https://other.example.ts.net:4173"));
        assertNull(cors.checkOrigin("http://device.example.ts.net:4173"));
        assertNull(policy("").checkOrigin(phone));
    }
}
