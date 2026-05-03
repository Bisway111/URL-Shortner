package com.urlshortner.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.filter.CorsFilter;

/**
 * Global CORS configuration.
 *
 * <p>Allows cross-origin requests from any origin so that:
 * <ul>
 *   <li>Swagger UI (served at /swagger-ui.html) can call the API via fetch()</li>
 *   <li>Any frontend application can consume the API without browser CORS blocks</li>
 * </ul>
 *
 * <p><strong>Note on the redirect endpoint ({@code GET /{shortCode}}):</strong>
 * When called via Swagger UI's "Execute" button, the browser fetch() follows the
 * 302 redirect to the external URL (e.g. google.com). That external site may not
 * have CORS headers, so the browser blocks it — this is expected browser behaviour
 * and does NOT mean the redirect is broken. Paste the short URL directly in the
 * address bar and it will redirect correctly.
 */
@Configuration
public class CorsConfig {

    @Bean
    public CorsFilter corsFilter() {
        CorsConfiguration config = new CorsConfiguration();

        // Allow all origins (safe for local dev; restrict to specific domains in prod)
        config.addAllowedOriginPattern("*");

        // Allow all standard HTTP methods
        config.addAllowedMethod("GET");
        config.addAllowedMethod("POST");
        config.addAllowedMethod("PUT");
        config.addAllowedMethod("PATCH");
        config.addAllowedMethod("DELETE");
        config.addAllowedMethod("OPTIONS");

        // Allow all headers (Content-Type, Authorization, etc.)
        config.addAllowedHeader("*");

        // Expose Location header so clients can read the redirect target
        config.addExposedHeader("Location");

        // Allow credentials (cookies, auth headers) — set to false for open APIs
        config.setAllowCredentials(false);

        // How long browsers cache the preflight response (1 hour)
        config.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);

        return new CorsFilter(source);
    }
}
