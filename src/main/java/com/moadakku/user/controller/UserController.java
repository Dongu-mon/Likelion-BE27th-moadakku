package com.moadakku.user.controller;

import com.moadakku.user.dto.SignupRequestDto;
import com.moadakku.user.service.PreferenceService;
import com.moadakku.user.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;

import java.net.URI;

@Controller
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;
    private final PreferenceService preferenceService;

    @GetMapping("/auth/signup")
    public String signupPage(Model model) {
        model.addAttribute("preferenceOptions", preferenceService.getOptions());
        return "user/signup";
    }

    // 일반 회원가입
    @PostMapping(
        value = "/auth/signup",
        consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE
    )
    public ResponseEntity<Void> signup(
            @Valid @ModelAttribute SignupRequestDto form) {

        userService.registerUser(form);

        return ResponseEntity
            .status(HttpStatus.SEE_OTHER)
            .location(URI.create("/auth/login"))
            .build();
    }
}
