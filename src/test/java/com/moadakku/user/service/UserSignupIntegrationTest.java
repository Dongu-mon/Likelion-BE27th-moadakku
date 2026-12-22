package com.moadakku.user.service;

import com.moadakku.color.entity.Color;
import com.moadakku.theme.entity.Theme;
import com.moadakku.color.repository.ColorRepository;
import com.moadakku.theme.repository.ThemeRepository;
import com.moadakku.user.dto.SignupRequestDto;
import com.moadakku.user.entity.EmailVerification;
import com.moadakku.user.entity.User;
import com.moadakku.user.entity.UserPreference;
import com.moadakku.user.enums.Role;
import com.moadakku.user.enums.SignupType;
import com.moadakku.user.enums.UserStatus;
import com.moadakku.user.enums.VerificationPurpose;
import com.moadakku.user.exception.SignupException;
import com.moadakku.user.repository.EmailVerificationRepository;
import com.moadakku.user.repository.UserPreferenceRepository;
import com.moadakku.user.repository.UserRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class UserSignupIntegrationTest {

    @Autowired
    private UserService userService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private EmailVerificationRepository emailVerificationRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private UserPreferenceRepository userPreferenceRepository;

    @Autowired
    private ColorRepository colorRepository;

    @Autowired
    private ThemeRepository themeRepository;

    @Autowired
    private EntityManager entityManager;

    private String loginId;
    private String email;
    private String nickname;
    private Color color;
    private Theme theme;

    private static final String PASSWORD = "Demo123!";

    @BeforeEach
    void setUp() {
        String suffix = UUID.randomUUID().toString()
            .replace("-", "")
            .substring(0, 12);

        loginId = "test" + suffix;
        email = loginId + "@example.com";
        nickname = loginId;

        color = colorRepository.save(new Color(suffix.substring(0, 8)));
        theme = themeRepository.save(new Theme(suffix.substring(0, 8)));
    }

    @Test
    @DisplayName("회원가입 성공 시 회원정보와 인증 사용 일시가 DB에 저장된다")
    void signupPersistsUserAndVerification() {

        EmailVerification verification = createVerification(true);

        Integer verificationId = verification.getId();

        User savedUser = userService.registerUser(
            createRequest(verificationId)
        );

        Integer userId = savedUser.getId();

        entityManager.flush();
        entityManager.clear();

        User foundUser = userRepository.findById(userId)
            .orElseThrow();

        EmailVerification foundVerification =
            emailVerificationRepository.findById(verificationId)
                .orElseThrow();

        assertEquals(loginId, foundUser.getLoginId());
        assertEquals(email, foundUser.getEmail());
        assertEquals(nickname, foundUser.getNickname());

        assertEquals(SignupType.NORMAL, foundUser.getSignupType());
        assertEquals(Role.USER, foundUser.getRole());
        assertEquals(UserStatus.ACTIVE, foundUser.getStatus());

        assertNotEquals(PASSWORD, foundUser.getPasswordHash());

        assertTrue(passwordEncoder.matches(
            PASSWORD, foundUser.getPasswordHash()
        ));

        assertNotNull(foundVerification.getVerifiedAt());
        assertNotNull(foundVerification.getUsedAt());
        assertTrue(foundVerification.isUsed());

        UserPreference preference = userPreferenceRepository.findByUser_Id(userId)
            .orElseThrow();
        assertEquals(color.getName(), preference.getColor().getName());
        assertEquals(theme.getName(), preference.getTheme().getName());
    }

    @Test
    @DisplayName("이메일 인증 미완료 상태에서는 회원가입할 수 없다")
    void unverifiedEmailCannotSignup() {

        EmailVerification verification = createVerification(false);

        SignupException exception = assertThrows(
            SignupException.class,
            () -> userService.registerUser(
                createRequest(verification.getId())
            )
        );

        assertEquals(
            SignupException.Reason.VALIDATION,
            exception.getReason()
        );

        entityManager.flush();
        entityManager.clear();

        assertFalse(userRepository.existsByLoginId(loginId));
        assertFalse(userRepository.existsByEmail(email));

        EmailVerification foundVerification =
            emailVerificationRepository.findById(verification.getId())
                .orElseThrow();

        assertNull(foundVerification.getUsedAt());
    }

    @Test
    @DisplayName("이미 사용된 이메일 인증정보로는 회원가입할 수 없다")
    void usedVerificationCannotSignup() {

        EmailVerification verification = createVerification(true);

        verification.markUsed(LocalDateTime.now());

        emailVerificationRepository.saveAndFlush(verification);

        SignupException exception = assertThrows(
            SignupException.class,
            () -> userService.registerUser(
                createRequest(verification.getId())
            )
        );

        assertEquals(
            SignupException.Reason.CONFLICT,
            exception.getReason()
        );

        assertFalse(userRepository.existsByLoginId(loginId));
        assertFalse(userRepository.existsByEmail(email));
    }

    private EmailVerification createVerification(boolean verified) {

        EmailVerification verification = new EmailVerification(
            email,
            passwordEncoder.encode("123456"),
            LocalDateTime.now().plusMinutes(5),
            VerificationPurpose.SIGNUP
        );

        if (verified) {
            verification.markVerified(LocalDateTime.now());
        }

        return emailVerificationRepository.saveAndFlush(verification);
    }

    private SignupRequestDto createRequest(Integer verificationId) {

        return new SignupRequestDto(
            loginId,
            PASSWORD,
            PASSWORD,
            nickname,
            email,
            verificationId,
            color.getId(),
            theme.getId()
        );
    }
}