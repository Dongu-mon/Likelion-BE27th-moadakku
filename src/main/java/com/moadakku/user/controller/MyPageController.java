package com.moadakku.user.controller;

import com.moadakku.common.security.UserPrincipal;
import com.moadakku.post.service.PostService;
import com.moadakku.sns.service.SocialService;
import com.moadakku.user.dto.PreferenceOptions;
import com.moadakku.user.dto.PreferenceUpdateRequest;
import com.moadakku.user.dto.ProfileUpdateRequest;
import com.moadakku.user.exception.DuplicateNicknameException;
import com.moadakku.user.exception.InvalidProfileImageException;
import com.moadakku.user.service.MyPageService;
import com.moadakku.user.service.PreferenceService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.View;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/users/me")
@RequiredArgsConstructor
public class MyPageController {

    private final MyPageService myPageService;
    private final PreferenceService preferenceService;
    private final PostService postService;
    private final SocialService socialService;

    // 마이페이지 화면
    @GetMapping
    public String getMyPage(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(name = "page", defaultValue = "0") int page,
            Model model) {

        // 로그인한 본인의 회원 ID만 사용
        Integer userId = principal.getUserId();
        model.addAttribute("profile", myPageService.getMyPage(userId));
        model.addAttribute("posts", postService.getMyPostSummaries(userId, page));
        model.addAttribute("userId", userId);
        SocialService.FollowCounts counts = socialService.getFollowCounts(userId);
        model.addAttribute("followerCount", counts.followerCount());
        model.addAttribute("followingCount", counts.followingCount());
        return "user/mypage";
    }

    // 프로필 수정 화면
    @GetMapping("/profile")
    public String getProfileForm(@AuthenticationPrincipal UserPrincipal principal, Model model) {
        return profileEditView(principal, model);
    }

    // 프로필 저장
    @PostMapping("/profile")
    public String updateProfile(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @ModelAttribute("profileForm") ProfileUpdateRequest request,
            BindingResult bindingResult,
            Model model,
            HttpServletRequest httpRequest,
            HttpServletResponse response,
            RedirectAttributes redirectAttributes) {

        // 입력값이 잘못되면 입력한 내용을 유지한 채 수정 화면을 다시 보여준다
        if (bindingResult.hasErrors()) {
            response.setStatus(HttpStatus.BAD_REQUEST.value());
            return profileEditView(principal, model);
        }

        try {
            myPageService.updateProfile(principal.getUserId(), request);
        } catch (DuplicateNicknameException exception) {
            bindingResult.rejectValue("nickname", "duplicate", exception.getMessage());
            response.setStatus(HttpStatus.CONFLICT.value());
            return profileEditView(principal, model);
        } catch (InvalidProfileImageException exception) {
            bindingResult.rejectValue("profileImage", "invalid", exception.getMessage());
            response.setStatus(HttpStatus.BAD_REQUEST.value());
            return profileEditView(principal, model);
        }

        redirectAttributes.addFlashAttribute("profileSaved", true);
        return redirectSeeOther(httpRequest, "/users/me");
    }

    // 선호 설정 화면. 화면 설계서에 따라 프로필 수정과 같은 화면을 쓴다
    @GetMapping("/preferences")
    public String getPreferenceForm(@AuthenticationPrincipal UserPrincipal principal, Model model) {
        return profileEditView(principal, model);
    }

    // 선호 설정 저장
    @PostMapping("/preferences")
    public String updatePreference(
            @AuthenticationPrincipal UserPrincipal principal,
            @ModelAttribute("preferenceForm") PreferenceUpdateRequest request,
            BindingResult bindingResult,
            Model model,
            HttpServletRequest httpRequest,
            HttpServletResponse response) {

        // 선호 색상·테마는 정해진 목록에서 하나씩 골라야 한다
        PreferenceOptions options = preferenceService.getOptions();
        if (options.isReady()) {
            if (!options.hasColor(request.colorId())) {
                bindingResult.rejectValue("colorId", "invalid", "선호 색상을 골라 주세요.");
            }
            if (!options.hasTheme(request.themeId())) {
                bindingResult.rejectValue("themeId", "invalid", "선호 테마를 골라 주세요.");
            }
        }

        if (bindingResult.hasErrors()) {
            response.setStatus(HttpStatus.BAD_REQUEST.value());
            return profileEditView(principal, model);
        }

        preferenceService.update(principal.getUserId(), request);
        return redirectSeeOther(httpRequest, "/users/me/preferences");
    }

    // 한 화면에 프로필과 선호 설정 폼이 함께 있다. 방금 제출한 폼은 입력값을 유지하고, 나머지는 저장된 값으로 채운다
    private String profileEditView(UserPrincipal principal, Model model) {
        Integer userId = principal.getUserId();
        if (!model.containsAttribute("profileForm")) {
            model.addAttribute("profileForm", myPageService.getProfileForm(userId));
        }
        if (!model.containsAttribute("preferenceForm")) {
            model.addAttribute("preferenceForm", preferenceService.getForm(userId));
        }
        model.addAttribute("profile", myPageService.getMyPage(userId));
        model.addAttribute("preferenceOptions", preferenceService.getOptions());
        model.addAttribute("preferenceRequired", preferenceService.isSelectionRequired(userId));
        return "user/profile-edit";
    }

    // API 명세서에 맞춰 302 대신 303으로 이동
    private String redirectSeeOther(HttpServletRequest request, String path) {
        request.setAttribute(View.RESPONSE_STATUS_ATTRIBUTE, HttpStatus.SEE_OTHER);
        return "redirect:" + path;
    }
}
