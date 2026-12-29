package com.moadakku.post.controller;

import com.moadakku.comment.entity.Comment;
import com.moadakku.post.entity.Post;
import com.moadakku.post.enums.PostStatus;
import com.moadakku.user.entity.User;
import com.moadakku.user.enums.SignupType;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 실제 로그인 세션으로 작품 등록과 댓글 목록을 호출해 본다. 로컬 MySQL을 쓰고 데이터는 롤백된다.
 */
@SpringBootTest(properties = "app.upload.dir=target/test-uploads")
@Transactional
class PostControllerTest {

    @Autowired private WebApplicationContext context;
    @Autowired private EntityManager entityManager;
    @Autowired private PasswordEncoder passwordEncoder;

    private MockMvc mvc;
    private MockHttpSession session;

    @BeforeEach
    void setUp() throws Exception {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();

        String loginId = "pt" + UUID.randomUUID().toString().substring(0, 8);
        String password = UUID.randomUUID().toString();
        entityManager.persist(new User(loginId, passwordEncoder.encode(password),
            loginId + "@example.com", loginId, SignupType.NORMAL));

        session = (MockHttpSession) mvc.perform(post("/auth/login").with(csrf())
                .param("loginId", loginId).param("password", password))
            .andReturn().getRequest().getSession(false);
        assertThat(session).isNotNull();
    }

    @Test
    @DisplayName("작품을 등록하면 등록한 작품의 상세 화면으로 이동한다")
    void createPostRedirectsToDetail() throws Exception {
        MockMultipartFile png = new MockMultipartFile("items[0].file", "a.png", "image/png", new byte[]{1});

        mvc.perform(multipart("/posts").file(png).param("content", "봄 다이어리").param("colorIds", "1").param("themeIds", "1").session(session).with(csrf()))
            .andExpect(status().is3xxRedirection())
            .andExpect(redirectedUrlPattern("/posts/*"));
    }

    @Test
    @DisplayName("사진 없이 작품을 등록하면 등록 화면에서 이유와 쓰던 내용을 보여준다")
    void createPostWithoutImage() throws Exception {
        mvc.perform(multipart("/posts").param("content", "봄 다이어리").session(session).with(csrf()))
            .andExpect(status().isBadRequest())
            .andExpect(content().string(containsString("작품 사진은 최소 1장 이상 업로드해야 합니다.")))
            .andExpect(content().string(containsString("봄 다이어리")));
    }

    @Test
    @DisplayName("올릴 수 없는 형식의 사진이면 등록 화면에서 이유를 보여준다")
    void createPostWithGif() throws Exception {
        MockMultipartFile gif = new MockMultipartFile("items[0].file", "a.gif", "image/gif", new byte[]{1});

        mvc.perform(multipart("/posts").file(gif).param("content", "봄 다이어리").session(session).with(csrf()))
            .andExpect(status().isBadRequest())
            .andExpect(content().string(containsString("10MB 이하의 jpg, png, webp만 올릴 수 있습니다.")));
    }

    @Test
    @DisplayName("작성자의 프로필 사진이 홈, 작품 상세, 댓글에 보인다")
    void authorProfileImage() throws Exception {
        String imageUrl = "/uploads/profiles/" + UUID.randomUUID() + ".png";
        String id = "pa" + UUID.randomUUID().toString().substring(0, 8);
        User author = new User(id, "hash", id + "@example.com", id, SignupType.NORMAL);
        author.changeProfileImage(imageUrl);
        entityManager.persist(author);
        Post post = new Post(author, "봄 다이어리", PostStatus.ACTIVE);
        entityManager.persist(post);
        entityManager.persist(new Comment(post, "예뻐요", author));
        entityManager.flush();

        mvc.perform(get("/").param("keyword", "봄 다이어리").session(session))
            .andExpect(status().isOk())
            .andExpect(content().string(containsString("src=\"" + imageUrl + "\"")));
        mvc.perform(get("/posts/" + post.getId()).session(session))
            .andExpect(status().isOk())
            .andExpect(content().string(containsString("src=\"" + imageUrl + "\"")));
        mvc.perform(get("/api/posts/" + post.getId() + "/comments").session(session))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items[0].author.profileImageUrl").value(imageUrl));
    }

    @Test
    @DisplayName("댓글 목록의 page나 size가 범위를 벗어나면 400으로 거절한다")
    void commentsWithInvalidPage() throws Exception {
        mvc.perform(get("/api/posts/1/comments").param("page", "-1").session(session))
            .andExpect(status().isBadRequest());
        mvc.perform(get("/api/posts/1/comments").param("size", "0").session(session))
            .andExpect(status().isBadRequest());
        mvc.perform(get("/api/comments/1/replies").param("size", "0").session(session))
            .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("일반 회원은 서버 지표를 볼 수 없다")
    void actuatorIsAdminOnly() throws Exception {
        mvc.perform(get("/actuator/prometheus").session(session))
            .andExpect(status().isForbidden());
    }
}
