package com.moadakku.common.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;

@Configuration
public class EmailVerificationSecurityConfig {

    @Bean
    @Order(1)
    public SecurityFilterChain emailVerificationSecurityFilterChain(
        HttpSecurity http
    ) throws Exception {

        var sendMatcher = PathPatternRequestMatcher
            .withDefaults()
            .matcher(
                HttpMethod.POST,
                "/api/auth/email-verifications"
            );

        var verifyMatcher = PathPatternRequestMatcher
            .withDefaults()
            .matcher(
                HttpMethod.POST,
                "/api/auth/email-verifications/verify"
            );

        http
            .securityMatcher(
                new org.springframework.security.web.util.matcher.OrRequestMatcher(
                    sendMatcher,
                    verifyMatcher
                )
            )
            .authorizeHttpRequests(auth -> auth
                .anyRequest().permitAll()
            )
            .csrf(csrf -> csrf
                .ignoringRequestMatchers(
                    sendMatcher,
                    verifyMatcher
                )
            );

        return http.build();
    }

    @Bean
    @Order(2)
    public SecurityFilterChain defaultSecurityFilterChain(
        HttpSecurity http
    ) throws Exception {

        http
            .authorizeHttpRequests(auth -> auth
                .requestMatchers(HttpMethod.GET, "/api/auth/login-ids/availability").permitAll()
                .anyRequest().authenticated()
            )
            .formLogin(form -> {})
            .httpBasic(basic -> {});

        return http.build();
    }
}
