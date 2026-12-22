package com.moadakku.post.service;

import com.moadakku.post.dto.PostLikeResponseDto;
import com.moadakku.post.entity.Post;
import com.moadakku.post.enums.PostStatus;
import com.moadakku.post.repository.PostRepository;
import com.moadakku.user.entity.User;
import com.moadakku.user.enums.SignupType;
import com.moadakku.user.repository.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
class PostLikeIntegrationTest {

    @Autowired
    private PostService postService;

    @Autowired
    private PostRepository postRepository;

    @Autowired
    private UserRepository userRepository;

    @Test
    @DisplayName("좋아요를 두 번 등록하거나 두 번 취소해도 결과가 같다")
    void likeAndUnlike() {
        User user = saveUser();
        Post post = postRepository.saveAndFlush(new Post(user, "봄 다이어리", PostStatus.ACTIVE));

        assertLike(postService.like(post.getId(), user.getId()), true, 1);
        assertLike(postService.like(post.getId(), user.getId()), true, 1);
        assertLike(postService.unlike(post.getId(), user.getId()), false, 0);
        assertLike(postService.unlike(post.getId(), user.getId()), false, 0);
    }

    @Test
    @DisplayName("없는 작품에 좋아요를 누르면 404로 거절한다")
    void postNotFound() {
        User user = saveUser();

        assertThatThrownBy(() -> postService.like(-1, user.getId()))
            .isInstanceOfSatisfying(ResponseStatusException.class,
                exception -> assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND));
    }

    private void assertLike(PostLikeResponseDto response, boolean liked, int likeCount) {
        assertThat(response.isLiked()).isEqualTo(liked);
        assertThat(response.getLikeCount()).isEqualTo(likeCount);
    }

    private User saveUser() {
        String id = "test" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        return userRepository.saveAndFlush(
            new User(id, "hash", id + "@example.com", id, SignupType.NORMAL));
    }
}
