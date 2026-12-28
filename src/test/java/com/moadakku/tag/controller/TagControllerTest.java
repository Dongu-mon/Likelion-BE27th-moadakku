package com.moadakku.tag.controller;

import com.moadakku.user.entity.User;
import com.moadakku.user.enums.SignupType;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.util.UUID;

import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.is;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 실제 로그인 세션으로 태그 목록을 조회해 본다. 로컬 MySQL을 쓰고 데이터는 롤백된다.
 */
@SpringBootTest
@Transactional
class TagControllerTest {

    @Autowired private WebApplicationContext context;
    @Autowired private EntityManager entityManager;
    @Autowired private PasswordEncoder passwordEncoder;

    private MockMvc mvc;
    private MockHttpSession session;

    @BeforeEach
    void setUp() throws Exception {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();

        String loginId = "tt" + UUID.randomUUID().toString().substring(0, 8);
        String password = UUID.randomUUID().toString();
        entityManager.persist(new User(loginId, passwordEncoder.encode(password),
            loginId + "@example.com", loginId, SignupType.NORMAL));

        session = (MockHttpSession) mvc.perform(post("/auth/login").with(csrf())
                .param("loginId", loginId).param("password", password))
            .andReturn().getRequest().getSession(false);
    }

    @Test
    @DisplayName("type을 보내지 않으면 문구 종류·색상·테마를 모두 돌려준다")
    void getAllTags() throws Exception {
        mvc.perform(get("/api/codes/product-tags").session(session))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[*].type", hasItems("CATEGORY", "COLOR", "THEME")))
            .andExpect(jsonPath("$[0].id").value("STICKER"))
            .andExpect(jsonPath("$[0].label").value("스티커"));
    }

    @Test
    @DisplayName("type을 보내면 그 종류만 돌려준다")
    void getTagsByType() throws Exception {
        mvc.perform(get("/api/codes/product-tags").param("type", "THEME").session(session))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[*].type", everyItem(is("THEME"))))
            .andExpect(jsonPath("$[0].id").isNumber());
    }

    @Test
    @DisplayName("없는 type은 400, 로그인하지 않으면 401이다")
    void rejectInvalidRequest() throws Exception {
        mvc.perform(get("/api/codes/product-tags").param("type", "MOOD").session(session))
            .andExpect(status().isBadRequest());
        mvc.perform(get("/api/codes/product-tags"))
            .andExpect(status().isUnauthorized());
    }
}
