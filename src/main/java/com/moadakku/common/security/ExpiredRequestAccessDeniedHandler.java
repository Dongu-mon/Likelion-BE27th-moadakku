package com.moadakku.common.security;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.access.AccessDeniedHandlerImpl;
import org.springframework.security.web.csrf.CsrfException;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

// 세션이 끝난 뒤 버튼을 누르면 CSRF 토큰이 맞지 않아 403이 난다. 이때 이유를 알려 준다.
//   API(/api/**): 403 + {"message": "..."}  (화면 JS가 message를 보여 준다)
//   화면 요청:   상태는 그대로 403. 오류 화면(error/403.html)이 권한 부족 대신 "요청이 만료됐어요"를 보여 준다
// CSRF가 아닌 진짜 권한 부족은 원래대로(403 오류 화면) 처리한다.
public class ExpiredRequestAccessDeniedHandler implements AccessDeniedHandler {

    // error/403.html이 이 값을 보고 안내 문구를 고른다 (오류 화면으로 넘어가도 요청 속성은 남는다)
    public static final String EXPIRED_ATTRIBUTE = "expiredRequest";

    private static final String EXPIRED_JSON =
        "{\"message\":\"로그인이 만료됐거나 화면을 오래 열어 두었어요. 새로고침한 뒤 다시 시도해 주세요.\"}";

    private final AccessDeniedHandler fallback = new AccessDeniedHandlerImpl();

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response,
                       AccessDeniedException exception) throws IOException, ServletException {
        if (!(exception instanceof CsrfException)) {
            fallback.handle(request, response, exception);
            return;
        }
        if (request.getRequestURI().startsWith(request.getContextPath() + "/api/")) {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            response.setContentType("application/json");
            response.setCharacterEncoding(StandardCharsets.UTF_8.name());
            response.getWriter().write(EXPIRED_JSON);
            return;
        }
        request.setAttribute(EXPIRED_ATTRIBUTE, true);
        fallback.handle(request, response, exception);
    }
}
