package com.moadakku.user.controller;

import com.moadakku.common.security.KakaoAuthenticationSuccessHandler;
import com.moadakku.common.security.PersistentLoginTokenService;
import com.moadakku.user.dto.KakaoSignupRequestDto;
import com.moadakku.user.entity.User;
import com.moadakku.user.exception.SignupException;
import com.moadakku.user.service.KakaoSignupService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;

@Controller
@RequiredArgsConstructor
@RequestMapping("/auth/kakao/signup")
public class KakaoSignupController {

    private final KakaoSignupService kakaoSignupService;
    private final PersistentLoginTokenService persistentLoginTokenService;

    private static final String VERIFIED_KAKAO_EMAIL =
        "VERIFIED_KAKAO_EMAIL";

    private final HttpSessionSecurityContextRepository
        contextRepository =
            new HttpSessionSecurityContextRepository();

    @GetMapping
    public String signupPage(
            HttpServletRequest request,
            Model model) {

        HttpSession session = request.getSession(false);

        if (!hasValidPendingSession(session)) {
            return "redirect:/auth/login";
        }

        String email = (String)
            session.getAttribute(VERIFIED_KAKAO_EMAIL);

        model.addAttribute(
            "form",
            new KakaoSignupRequestDto("", "", email, null)
        );

        return "user/kakao-signup";
    }

    @PostMapping(
        consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE
    )
    public String signup(
            @Valid @ModelAttribute("form")
            KakaoSignupRequestDto form,
            BindingResult bindingResult,
            HttpServletRequest request,
            HttpServletResponse response,
            Model model) {

        HttpSession session = request.getSession(false);

        if (!hasValidPendingSession(session)) {
            response.setStatus(400);
            model.addAttribute(
                "errorMessage",
                "카카오 인증이 만료되었습니다."
            );
            return "user/kakao-signup";
        }

        if (bindingResult.hasErrors()) {
            response.setStatus(400);
            return "user/kakao-signup";
        }

        String socialUserId = (String) session.getAttribute(
            KakaoAuthenticationSuccessHandler.PENDING_KAKAO_ID
        );

        String verifiedKakaoEmail = (String)
            session.getAttribute(VERIFIED_KAKAO_EMAIL);

        User user;

        try {
            user = kakaoSignupService.register(
                form,
                socialUserId,
                verifiedKakaoEmail
            );

        } catch (org.springframework.dao.DataIntegrityViolationException exception) {

            if (!com.moadakku.user.exception.KakaoDuplicateConflict.matches(exception)) {
                throw exception;
            }

            response.setStatus(409);
            model.addAttribute(
                "errorMessage",
                "이미 등록된 회원정보 또는 카카오 계정입니다."
            );

            return "user/kakao-signup";

        } catch (SignupException exception) {

            response.setStatus(
                exception.getReason()
                    == SignupException.Reason.CONFLICT
                    ? 409 : 400
            );

            model.addAttribute(
                "errorMessage",
                exception.getMessage()
            );

            return "user/kakao-signup";
        }

        // 임시 가입 정보 제거
        session.removeAttribute(
            KakaoAuthenticationSuccessHandler.PENDING_KAKAO_ID
        );

        session.removeAttribute(
            KakaoAuthenticationSuccessHandler.PENDING_KAKAO_EXPIRES_AT
        );

        session.removeAttribute(VERIFIED_KAKAO_EMAIL);

        request.changeSessionId();

        // 회원가입 완료 후 정식 로그인 세션 발급
        var principal =
            new com.moadakku.common.security.MemberPrincipal(user);

        principal.eraseCredentials();

        var authentication =
            UsernamePasswordAuthenticationToken.authenticated(
                principal,
                null,
                principal.getAuthorities()
            );

        SecurityContext context =
            SecurityContextHolder.createEmptyContext();

        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);

        contextRepository.saveContext(
            context, request, response
        );

        persistentLoginTokenService.startLogin(request, response, user.getId(), false);

        response.setStatus(303);

        response.setHeader(
            "Location",
            request.getContextPath() + "/"
        );

        return null;
    }

    private boolean hasValidPendingSession(
            HttpSession session) {

        if (session == null) {
            return false;
        }

        Object socialUserId = session.getAttribute(
            KakaoAuthenticationSuccessHandler.PENDING_KAKAO_ID
        );

        Object expiresAt = session.getAttribute(
            KakaoAuthenticationSuccessHandler.PENDING_KAKAO_EXPIRES_AT
        );

        return socialUserId instanceof String id
            && !id.isBlank()
            && expiresAt instanceof Long expiry
            && System.currentTimeMillis() < expiry;
    }
}