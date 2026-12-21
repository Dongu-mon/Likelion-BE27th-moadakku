package com.moadakku.user.repository;

import com.moadakku.user.entity.User;
import com.moadakku.user.enums.Role;
import com.moadakku.user.enums.SignupType;
import com.moadakku.user.enums.UserStatus;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class UserRepositoryTest {

    private final UserRepository userRepository;
    private final EntityManager entityManager;

    @Autowired
    UserRepositoryTest(UserRepository userRepository,
                       EntityManager entityManager) {
        this.userRepository = userRepository;
        this.entityManager = entityManager;
    }

    @Test
    void saveAndFindUser() {
        String suffix = UUID.randomUUID().toString()
            .replace("-", "")
            .substring(0, 12);

        String loginId = "test" + suffix;
        String email = loginId + "@example.com";
        String nickname = loginId;
        String passwordHash = new BCryptPasswordEncoder()
            .encode("Test1234!");

        User user = new User(
            loginId,
            passwordHash,
            email,
            nickname,
            SignupType.NORMAL
        );

        User savedUser = userRepository.saveAndFlush(user);

        assertNotNull(savedUser.getId());

        Integer userId = savedUser.getId();

        entityManager.clear();

        User foundUser = userRepository.findById(userId)
            .orElseThrow();

        assertEquals(loginId, foundUser.getLoginId());
        assertEquals(email, foundUser.getEmail());
        assertEquals(nickname, foundUser.getNickname());
        assertEquals(passwordHash, foundUser.getPasswordHash());
        assertEquals(SignupType.NORMAL, foundUser.getSignupType());
        assertEquals(Role.USER, foundUser.getRole());
        assertEquals(UserStatus.ACTIVE, foundUser.getStatus());

        assertNotNull(foundUser.getCreatedAt());
        assertNotNull(foundUser.getUpdatedAt());

        assertEquals(userId, userRepository.findByLoginId(loginId)
            .orElseThrow().getId());

        assertEquals(userId, userRepository.findByEmail(email)
            .orElseThrow().getId());

        assertTrue(userRepository.existsByLoginId(loginId));
        assertTrue(userRepository.existsByEmail(email));
    }
}
