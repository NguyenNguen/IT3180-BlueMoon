
package com.bluemoon.config;

import java.util.List;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

/**
 * Configuration class for Spring Security.
 *
 * This class defines security settings for the application,
 * including CORS configuration, CSRF protection, and
 * HTTP request authorization.
 *
 * @author BlueMoon Team
 */
@Configuration
public class SecurityConfig {

    /**
     * Configures the security filter chain for HTTP requests.
     *
     * CORS is enabled to allow requests from the frontend.
     * CSRF protection is disabled because the application
     * currently uses a stateless API approach.
     *
     * All HTTP requests are temporarily permitted without
     * authentication to support initial development and testing.
     * JWT authentication will be configured later.
     *
     * @param http the HttpSecurity object used to configure
     *             web-based security
     * @return the configured SecurityFilterChain
     * @throws Exception if an error occurs during configuration
     */
    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http)
            throws Exception {

        http
                // Configure Cross-Origin Resource Sharing (CORS).
                .cors(cors -> cors
                        .configurationSource(corsConfigurationSource())
                )

                // Disable CSRF protection for the current API configuration.
                .csrf(csrf -> csrf.disable())

                // Configure authorization rules for HTTP requests.
                .authorizeHttpRequests(auth -> auth
                        // Temporarily allow all requests during the first
                        // development week. JWT authentication will be
                        // implemented here in a later development phase.
                        .anyRequest().permitAll()
                );

        // Build and return the configured security filter chain.
        return http.build();
    }

    /**
     * Defines the Cross-Origin Resource Sharing (CORS) configuration.
     *
     * The configuration allows the React frontend running on
     * localhost:5173 to communicate with the Spring Boot backend.
     *
     * @return the CORS configuration source applied to all endpoints
     */
    @Bean
    public CorsConfigurationSource corsConfigurationSource() {

        // Create a new CORS configuration.
        CorsConfiguration config = new CorsConfiguration();

        // Specify the allowed frontend origin.
        // Vite React uses port 5173 by default.
        config.setAllowedOrigins(List.of("http://localhost:5173"));

        // Specify the allowed HTTP methods.
        config.setAllowedMethods(
                List.of("GET", "POST", "PUT", "DELETE", "OPTIONS")
        );

        // Allow all HTTP request headers.
        config.setAllowedHeaders(List.of("*"));

        // Allow credentials such as cookies and authorization headers.
        config.setAllowCredentials(true);

        // Create a URL-based CORS configuration source.
        UrlBasedCorsConfigurationSource source =
                new UrlBasedCorsConfigurationSource();

        // Apply the CORS configuration to all API endpoints.
        source.registerCorsConfiguration("/**", config);

        return source;
    }
}
