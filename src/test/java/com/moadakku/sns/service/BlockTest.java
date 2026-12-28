package com.moadakku.sns.service;

import com.moadakku.comment.dto.CommentCreateRequestDto;
import com.moadakku.comment.entity.Comment;
import com.moadakku.comment.service.CommentService;
import com.moadakku.post.entity.Post;
import com.moadakku.post.enums.PostStatus;
import com.moadakku.post.repository.PostRepository;
import com.moadakku.post.service.PostService;
import com.moadakku.profile.service.ProfileService;
import com.moadakku.sns.exception.BlockedUserException;
import com.moadakku.user.entity.User;
import com.moadakku.user.enums.SignupType;
import com.moadakku.user.repository.UserRepository;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 차단하면 두 회원 사이의 직접적인 관계만 끊긴다. 로컬 MySQL을 쓰고 데이터는 롤백된다.
 */
@SpringBootTest
@Transactional
class BlockTest {

    @Autowired private SocialService socialService;
    @Autowired private PostService postService;
    @Autowired private CommentService commentService;
    @Autowired private ProfileService profileService;
    @Autowired private PostRepository postRepository;
    @Autowired private UserRepository userRepository;

    private User me;
    private User other;
    private User third;
    private Post othersPost;

    @BeforeEach
    void setUp() {
        me = saveUser();
        other = saveUser();
        third = saveUser();
        othersPost = postRepository.saveAndFlush(new Post(other, "봄 다이어리", PostStatus.ACTIVE));
    }

    @ParameterizedTest(name = "내가 차단했는지: {0}")
    @ValueSource(booleans = {true, false})
    @DisplayName("누가 차단했든 서로의 작품을 보거나 좋아요·댓글·스크랩을 할 수 없다")
    void cannotUseBlockedUsersPost(boolean blockedByMe) {
        block(blockedByMe);
        Integer postId = othersPost.getId();
        Integer myId = me.getId();

        assertBlocked(() -> postService.getPostDetail(postId, myId));
        assertBlocked(() -> postService.like(postId, myId));
        assertBlocked(() -> commentService.createComment(postId, content("안녕하세요"), myId));
        assertBlocked(() -> commentService.getComments(postId, myId, PageRequest.of(0, 20)));
        assertBlocked(() -> socialService.addScrap(postId, myId));
        assertBlocked(() -> socialService.getFollowers(other.getId(), myId));
        assertThat(profileService.getProfile(other.getId(), myId).hidden()).isTrue();
    }

    @ParameterizedTest(name = "내가 차단했는지: {0}")
    @ValueSource(booleans = {true, false})
    @DisplayName("전에 스크랩한 작품은 차단하면 숨기고 해제하면 다시 보여준다")
    void hideScrap(boolean blockedByMe) {
        socialService.addScrap(othersPost.getId(), me.getId());
        assertThat(postService.getScrappedPostSummaries(me.getId(), 0).getTotalElements()).isEqualTo(1);

        block(blockedByMe);
        assertThat(postService.getScrappedPostSummaries(me.getId(), 0).getTotalElements()).isZero();

        socialService.unblock(blockedByMe ? me.getId() : other.getId(), blockedByMe ? other.getId() : me.getId());
        assertThat(postService.getScrappedPostSummaries(me.getId(), 0).getTotalElements()).isEqualTo(1);
    }

    @Test
    @DisplayName("다른 회원의 작품에서는 차단한 회원의 댓글이 보이지만 답글은 달 수 없다")
    void commentOnThirdUsersPost() {
        Post thirdsPost = postRepository.saveAndFlush(new Post(third, "여름 다이어리", PostStatus.ACTIVE));
        Comment comment = commentService.createComment(thirdsPost.getId(), content("예뻐요"), other.getId());
        block(true);

        assertThat(commentService.getComments(thirdsPost.getId(), me.getId(), PageRequest.of(0, 20)))
            .extracting(Comment::getId).containsExactly(comment.getId());
        assertBlocked(() -> commentService.createReply(comment.getId(), content("저도요"), me.getId()));
        commentService.createReply(comment.getId(), content("고마워요"), third.getId());
    }

    private void block(boolean blockedByMe) {
        if (blockedByMe) {
            socialService.block(me.getId(), other.getId());
        } else {
            socialService.block(other.getId(), me.getId());
        }
    }

    private void assertBlocked(ThrowingCallable call) {
        assertThatThrownBy(call).isInstanceOfSatisfying(BlockedUserException.class,
            exception -> assertThat(exception.getUserId()).isEqualTo(other.getId()));
    }

    private CommentCreateRequestDto content(String text) {
        CommentCreateRequestDto dto = new CommentCreateRequestDto();
        ReflectionTestUtils.setField(dto, "content", text);
        return dto;
    }

    private User saveUser() {
        String id = "test" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        return userRepository.saveAndFlush(
            new User(id, "hash", id + "@example.com", id, SignupType.NORMAL));
    }
}
