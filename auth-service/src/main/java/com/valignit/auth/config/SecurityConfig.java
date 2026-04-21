package com.valignit.auth.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class SecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        // Cost factor 12 - a reasonable default that resists GPU brute-force while
        // staying fast enough for interactive logins on a modest container.
        return new BCryptPasswordEncoder(12);
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            // The auth service is stateless - no HTTP session is needed as every
            // caller presents credentials or a JWT on each request.
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            // CSRF protection is disabled because the API is only consumed by
            // token-authenticated clients, never from a browser form.
            .csrf(csrf -> csrf.disable())
            // Allow everything through Spring Security - authentication itself is
            // handled by the controller. Authorization for downstream resources
            // lives in the product-service.
            .authorizeHttpRequests(a -> a
                    .requestMatchers("/actuator/health", "/actuator/info").permitAll()
                    .requestMatchers("/api/auth/**").permitAll()
                    .anyRequest().denyAll()
            )
            .headers(h -> h
                    .frameOptions(f -> f.deny())
                    .contentTypeOptions(c -> {})
                    .xssProtection(x -> {})
            );
        return http.build();
    }
}
