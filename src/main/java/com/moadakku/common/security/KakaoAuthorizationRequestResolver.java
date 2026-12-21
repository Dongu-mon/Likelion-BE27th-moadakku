package com.moadakku.common.security;

import com.moadakku.user.controller.KakaoLinkController;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.web.DefaultOAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationRequest;

import java.util.Objects;

public class KakaoAuthorizationRequestResolver
        implements OAuth2AuthorizationRequestResolver {

    public static final String LINK_STATE =
        "KAKAO_LINK_STATE";

    private final DefaultOAuth2AuthorizationRequestResolver delegate;

    public KakaoAuthorizationRequestResolver(
            ClientRegistrationRepository repository) {

        this.delegate =
            new DefaultOAuth2AuthorizationRequestResolver(
                repository,
                "/oauth2/authorization"
            );
    }

    @Override
    public OAuth2AuthorizationRequest resolve(
            HttpServletRequest request) {

        return bindLinkState(
            request,
            delegate.resolve(request)
        );
    }

    @Override
    public OAuth2AuthorizationRequest resolve(
            HttpServletRequest request,
            String registrationId) {

        return bindLinkState(
            request,
            delegate.resolve(request, registrationId)
        );
    }

    private OAuth2AuthorizationRequest bindLinkState(
            HttpServletRequest request,
            OAuth2AuthorizationRequest authorizationRequest) {

        if (authorizationRequest == null) {
            return null;
        }

        HttpSession session = request.getSession(false);

        if (session == null) {
            return authorizationRequest;
        }

        Object userId = session.getAttribute(
            KakaoLinkController.LINK_USER_ID
        );

        Object expiresAt = session.getAttribute(
            KakaoLinkController.LINK_EXPIRES_AT
        );

        Authentication authentication =
            SecurityContextHolder.getContext()
                .getAuthentication();

        boolean validLinkRequest =
            authentication != null
            && authentication.isAuthenticated()
            && authentication.getPrincipal()
                instanceof MemberPrincipal principal
            && Objects.equals(principal.getUserId(), userId)
            && expiresAt instanceof Long expiry
            && System.currentTimeMillis() < expiry
            && session.getAttribute(LINK_STATE) == null
            && "kakao".equals(
                authorizationRequest.getAttribute("registration_id")
            );

        if (validLinkRequest) {

            session.setAttribute(
                LINK_STATE,
                authorizationRequest.getState()
            );

        } else {

            clearLinkSession(session);
        }

        return authorizationRequest;
    }

    public static void clearLinkSession(HttpSession session) {

        if (session == null) {
            return;
        }

        session.removeAttribute(LINK_STATE);

        session.removeAttribute(
            KakaoLinkController.LINK_USER_ID
        );

        session.removeAttribute(
            KakaoLinkController.LINK_EXPIRES_AT
        );
    }
}