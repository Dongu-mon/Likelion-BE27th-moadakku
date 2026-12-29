package com.moadakku.common.security;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import com.moadakku.user.repository.UserRepository;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;

@Configuration
public class EmailVerificationSecurityConfig {

    @Bean
    @Order(1)
    public SecurityFilterChain emailVerificationSecurityFilterChain(
            HttpSecurity http) throws Exception {

        var sendMatcher =
            PathPatternRequestMatcher.withDefaults().matcher(
                HttpMethod.POST,
                "/api/auth/email-verifications"
            );

        var verifyMatcher =
            PathPatternRequestMatcher.withDefaults().matcher(
                HttpMethod.POST,
                "/api/auth/email-verifications/verify"
            );

        http
            .securityMatcher(
                new OrRequestMatcher(
                    sendMatcher,
                    verifyMatcher,
                    PathPatternRequestMatcher.withDefaults().matcher(
                        HttpMethod.POST, "/api/auth/login-id-recovery/requests"
                    ),
                    PathPatternRequestMatcher.withDefaults().matcher(
                        HttpMethod.POST, "/api/auth/login-id-recovery/verify"
                    ),
                    PathPatternRequestMatcher.withDefaults().matcher(
                        HttpMethod.POST, "/api/auth/password-resets/requests"
                    ),
                    PathPatternRequestMatcher.withDefaults().matcher(
                        HttpMethod.POST, "/api/auth/password-resets/verify"
                    ),
                    PathPatternRequestMatcher.withDefaults().matcher(
                        HttpMethod.POST, "/api/auth/password-resets/confirm"
                    )
                )
            )
            .authorizeHttpRequests(auth -> auth
                .anyRequest().permitAll()
            );

        return http.build();
    }

    @Bean
    @Order(2)
    public SecurityFilterChain defaultSecurityFilterChain(
            HttpSecurity http,
            ObjectProvider<ClientRegistrationRepository>
                registrationProvider,
            ObjectProvider<KakaoAuthenticationSuccessHandler>
                successHandlerProvider,
            UserRepository userRepository,
            PersistentLoginTokenService persistentLoginTokenService,
            ObjectProvider<KakaoAuthenticationFailureHandler>
                failureHandlerProvider) throws Exception {

        http
            .authorizeHttpRequests(auth -> auth

                .requestMatchers(
                    HttpMethod.GET,

                    "/auth/login",
                    "/auth/signup",
                    "/auth/kakao/signup",
                    "/auth/find-id",
                    "/auth/password-reset",
                    "/api/auth/login-ids/availability",
                    "/api/auth/nicknames/availability"
                ).permitAll()

                .requestMatchers(
                    HttpMethod.POST,
                    "/auth/login",
                    "/auth/signup",
                    "/auth/kakao/signup"
                ).permitAll()

                .requestMatchers(
                    "/oauth2/authorization/kakao",
                    "/login/oauth2/code/kakao",
                    "/css/**",
                    "/js/**",
                    "/images/**",
                    "/favicon.ico",
                    "/error"
                ).permitAll()

                // 관리자 화면/API와 서버 상태(actuator)는 ADMIN 권한만
                .requestMatchers("/admin/**", "/api/admin/**", "/actuator/**").hasRole("ADMIN")

                .anyRequest().authenticated()
            )

            .exceptionHandling(exceptions -> exceptions
                // 세션이 끝나 CSRF 토큰이 안 맞으면 이유를 알려 준다 (그 밖의 권한 부족은 403 화면 그대로)
                .accessDeniedHandler(new ExpiredRequestAccessDeniedHandler())
                .defaultAuthenticationEntryPointFor(
                    new org.springframework.security.web.authentication.HttpStatusEntryPoint(
                        org.springframework.http.HttpStatus.UNAUTHORIZED
                    ),
                    org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher
                        .withDefaults()
                        .matcher("/api/**")
                )
            )
            .formLogin(form -> form
                .loginPage("/auth/login")
                .loginProcessingUrl("/auth/login")
                .usernameParameter("loginId")
                .passwordParameter("password")

                .successHandler(
                    (request, response, authentication) -> {

                        UserPrincipal principal =
                            (UserPrincipal) authentication.getPrincipal();

                        persistentLoginTokenService.startLogin(
                            request, response, principal.getUserId(),
                            "true".equals(request.getParameter("persistentLogin"))
                        );

                        response.setStatus(303);

                        response.setHeader(
                            "Location",
                            request.getContextPath() + "/"
                        );
                    }
                )

                .failureHandler(
                    (request, response, exception) -> {

                        response.setStatus(303);

                        response.setHeader(
                            "Location",
                            request.getContextPath()
                                + "/auth/login?error"
                        );
                    }
                )

                .permitAll()
            )

            .sessionManagement(session -> session
                .sessionFixation(fixation ->
                    fixation.changeSessionId()
                )
            )

            .logout(logout -> logout

                .logoutUrl("/auth/logout")
                .invalidateHttpSession(true)
                .clearAuthentication(true)
                .addLogoutHandler((request, response, authentication) ->
                    persistentLoginTokenService.revokeCurrent(request, response)
                )
                .deleteCookies("JSESSIONID")

                .logoutSuccessHandler(
                    (request, response, authentication) -> {

                        response.setStatus(303);

                        response.setHeader(
                            "Location",
                            request.getContextPath()
                                + "/auth/login"
                        );
                    }
                )

                .permitAll()
            );

        http.addFilterBefore(
            new UserSessionValidationFilter(userRepository, persistentLoginTokenService),
            AuthorizationFilter.class
        );

        ClientRegistrationRepository registrations =
            registrationProvider.getIfAvailable();

        // 카카오 설정이 존재하는 환경에서만 OAuth2 활성화
        if (registrations != null) {

            http.oauth2Login(oauth2 -> oauth2

                .loginPage("/auth/login")

                .authorizationEndpoint(endpoint -> endpoint
                    .authorizationRequestResolver(
                        new KakaoAuthorizationRequestResolver(
                            registrations
                        )
                    )
                )

                .successHandler(
                    successHandlerProvider.getObject()
                )

                .failureHandler(
                    failureHandlerProvider.getObject()
                )
            );
        }

        return http.build();
    }
}
