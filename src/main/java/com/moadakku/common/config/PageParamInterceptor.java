package com.moadakku.common.config;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.HandlerInterceptor;

// 모든 목록의 page 값을 한 곳에서 검사한다.
// page=200000000처럼 큰 값이면 건너뛸 행 수(page × size)가 int 범위를 넘어 목록마다 500이 났다.
// 음수도 PageRequest가 예외를 던져 500이 나므로 함께 400으로 막는다.
// 여기서 던진 예외는 컨트롤러 예외와 똑같이 처리된다: API는 {"message": "..."}, 화면은 한국어 400 오류 화면
public class PageParamInterceptor implements HandlerInterceptor {

    static final int MAX_PAGE = 10_000;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        String page = request.getParameter("page");
        if (page == null || page.isBlank()) {
            return true;
        }
        int value;
        try {
            value = Integer.parseInt(page.strip());
        } catch (NumberFormatException e) {
            return true;   // 숫자가 아니면 컨트롤러의 형식 검사가 400으로 처리한다
        }
        if (value < 0 || value > MAX_PAGE) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "페이지 번호는 0부터 " + MAX_PAGE + "까지 쓸 수 있어요.");
        }
        return true;
    }
}
