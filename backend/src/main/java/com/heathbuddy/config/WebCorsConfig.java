package com.heathbuddy.config;

import java.util.ArrayList;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebCorsConfig implements WebMvcConfigurer {
    private final List<String> origins = new ArrayList<>(List.of(
            "http://localhost:5173", "http://127.0.0.1:5173",
            "http://localhost:4173", "http://127.0.0.1:4173"));

    public WebCorsConfig(@Value("${app.android-origin:}") String androidOrigin) {
        if (androidOrigin.matches("https://[a-z0-9-]+(?:\\.[a-z0-9-]+)+\\.ts\\.net:4173")) {
            origins.add(androidOrigin);
        }
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/api/**")
                .allowedOrigins(origins.toArray(String[]::new))
                .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS")
                .allowedHeaders("Content-Type", "X-CSRF-TOKEN", "X-User-Id")
                .allowCredentials(true)
                .maxAge(3600);
    }
}
