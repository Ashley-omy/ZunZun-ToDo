package com.zunzuntodo.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

/**
 * Deny by default (NFR-1). The API is stateless: no HTTP session is ever
 * created, because the instance may stop and restart at any time
 * (SDS 5.5, decisions 9 and 12).
 *
 * <p>There is deliberately <strong>no CORS configuration</strong>: the browser
 * only ever talks to the Next.js origin, which proxies to this API
 * (SDS 5.5, decision 5).
 */
@Configuration
@EnableWebSecurity
class SecurityConfig {

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, ZunZunToDoProperties properties) throws Exception {
        return http
                // Safe without CSRF tokens: requests are authorized by a bearer
                // token held in memory, and the cookie-bearing refresh endpoint
                // is protected by SameSite=Lax plus an Origin allowlist (NFR-4).
                .csrf(AbstractHttpConfigurer::disable)
                .cors(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .headers(Customizer.withDefaults())
                // An API answers an unauthenticated request with 401, not with a
                // redirect to a login page. The resource server configuration in
                // T2 replaces this with its own bearer-token entry point.
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                .authorizeHttpRequests(requests -> requests
                        // Public: Cloud Run start-up checks and the web app's status check.
                        .requestMatchers("/api/actuator/health", "/api/actuator/health/**").permitAll()
                        .anyRequest().authenticated())
                // Runs before authentication, so a request from anywhere but the
                // proxy never reaches the application.
                .addFilterBefore(new OriginSecretFilter(properties.originSecret()),
                        UsernamePasswordAuthenticationFilter.class)
                .build();
    }

}
