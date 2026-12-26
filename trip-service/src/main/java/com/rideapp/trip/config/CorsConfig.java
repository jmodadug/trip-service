package com.rideapp.trip.config;

import com.rideapp.trip.constants.ApiPaths;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Lets the websites in app.cors.allowed-origins call the API from a browser: the JSON content type and our
 * X-User-Id / X-Request-Id headers, and the response's X-Request-Id readable by the page.
 * Any other website is refused (403) by the browser's pre-check.
 */
@Configuration
@RequiredArgsConstructor
public class CorsConfig implements WebMvcConfigurer {

    private final CorsProperties cors;

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping(ApiPaths.API_V1 + "/**")
                .allowedOrigins(cors.allowedOrigins().toArray(String[]::new))
                .allowedMethods("GET", "POST", "PUT", "PATCH", "DELETE")
                .allowedHeaders("Content-Type", "Accept", ApiPaths.USER_ID_HEADER, ApiPaths.REQUEST_ID_HEADER)
                .exposedHeaders(ApiPaths.REQUEST_ID_HEADER);
    }
}
