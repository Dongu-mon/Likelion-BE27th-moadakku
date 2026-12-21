package com.moadakku.user.entity;

import com.moadakku.user.enums.Role;
import com.moadakku.user.enums.SignupType;
import com.moadakku.user.enums.UserStatus;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class UserTest {

    @Test
    void newUserHasDefaultRoleAndStatus() {
        User user = new User(
            "testuser",
            "test-password-hash",
            "test@example.com",
            "테스트회원",
            SignupType.NORMAL
        );

        assertEquals(Role.USER, user.getRole());
        assertEquals(UserStatus.ACTIVE, user.getStatus());
        assertFalse(user.isAdmin());
    }

    @Test
    void constructorStoresRegistrationFields() {
        User user = new User(
            "testuser",
            "test-password-hash",
            "test@example.com",
            "테스트회원",
            SignupType.NORMAL
        );

        assertEquals("testuser", user.getLoginId());
        assertEquals("test-password-hash", user.getPasswordHash());
        assertEquals("test@example.com", user.getEmail());
        assertEquals("테스트회원", user.getNickname());
        assertEquals(SignupType.NORMAL, user.getSignupType());
    }
}
