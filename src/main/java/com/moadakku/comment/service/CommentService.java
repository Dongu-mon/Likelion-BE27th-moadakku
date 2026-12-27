package com.moadakku.comment.service;

import com.moadakku.comment.dto.CommentCreateRequestDto;
import com.moadakku.comment.dto.CommentUpdateRequestDto;
import com.moadakku.comment.dto.ReplyCountDto;
import com.moadakku.comment.entity.Comment;
import com.moadakku.comment.enums.CommentStatus;
import com.moadakku.comment.repository.CommentRepository;
import com.moadakku.notification.event.NotificationEvent;
import com.moadakku.post.entity.Post;
import com.moadakku.post.enums.PostStatus;
import com.moadakku.post.repository.PostRepository;
import com.moadakku.sns.exception.BlockedUserException;
import com.moadakku.sns.repository.BlockRepository;
import com.moadakku.user.entity.User;
import com.moadakku.user.enums.UserStatus;
import com.moadakku.user.repository.UserRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@Transactional(readOnly = true)
public class CommentService {
    private final CommentRepository commentRepository;
    private final PostRepository postRepository;
    private final UserRepository userRepository;
    private final BlockRepository blockRepository;
    private final ApplicationEventPublisher eventPublisher;

    public CommentService(CommentRepository commentRepository, PostRepository postRepository, UserRepository userRepository,
                          BlockRepository blockRepository, ApplicationEventPublisher eventPublisher) {
        this.commentRepository = commentRepository;
        this.postRepository = postRepository;
        this.userRepository = userRepository;
        this.blockRepository = blockRepository;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public Comment createComment(Integer postId, CommentCreateRequestDto dto, Integer userId) {
        Post post = getActivePost(postId);
        validateNotBlocked(post.getUser(), userId);
        User user = getUser(userId);
        Comment comment = commentRepository.save(new Comment(post, dto.getContent(), user));

        // 작품 작성자에게 댓글 알림. 실제 저장은 커밋된 뒤 NotificationEventListener가 한다
        eventPublisher.publishEvent(NotificationEvent.comment(comment));
        return comment;
    }

    @Transactional
    public Comment createReply(Integer parentId, CommentCreateRequestDto dto, Integer userId) {
        // 원댓글을 잠그고 읽는다
        Comment parent = commentRepository.findByIdForUpdate(parentId)
            .filter(c -> c.getStatus() == CommentStatus.ACTIVE && c.getPost().getStatus() == PostStatus.ACTIVE)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "댓글이 존재하지 않습니다."));

        if (parent.getParent() != null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "대댓글에는 답글을 작성할 수 없습니다.");
        }

        // 작품 작성자나 원댓글 작성자와 차단한 사이면 답글을 달 수 없다
        validateNotBlocked(parent.getPost().getUser(), userId);
        validateNotBlocked(parent.getUser(), userId);

        User user = getUser(userId);

        Comment reply = commentRepository.save(parent.reply(dto.getContent(), user));

        // 원댓글 작성자에게 답글 알림
        eventPublisher.publishEvent(NotificationEvent.reply(reply));
        return reply;
    }

    public Page<Comment> getComments(Integer postId, Integer userId, Pageable pageable) {
        validateNotBlocked(getActivePost(postId).getUser(), userId);

        return commentRepository.findVisibleTopLevelComments(postId, CommentStatus.ACTIVE, pageable);
    }

    public Page<Comment> getReplies(Integer parentId, Integer userId, Pageable pageable) {
        Comment parent = commentRepository.findByIdAndPost_Status(parentId, PostStatus.ACTIVE)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "댓글이 존재하지 않습니다."));
        validateNotBlocked(parent.getPost().getUser(), userId);

        return commentRepository.findAllByParent_IdAndStatusOrderByCreatedAtAscIdAsc(
            parentId, CommentStatus.ACTIVE, pageable);
    }

    @Transactional
    public Comment updateComment(Integer commentId, CommentUpdateRequestDto dto, Integer userId) {
        Comment comment = getActiveComment(commentId);

        validateLoginUser(comment, userId);

        comment.edit(dto.getContent());
        return comment;
    }

    @Transactional
    public void deleteComment(Integer commentId, Integer userId) {
        Comment comment = getActiveComment(commentId);
        validateLoginUser(comment, userId);
        comment.delete();

    }

    private Post getActivePost(Integer postId) {
        return postRepository.findByIdAndStatusAndUser_Status(postId, PostStatus.ACTIVE, UserStatus.ACTIVE)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "게시글이 존재하지 않습니다."));
    }

    private Comment getActiveComment(Integer commentId) {
        return commentRepository
            .findByIdAndStatusAndPost_Status(commentId, CommentStatus.ACTIVE, PostStatus.ACTIVE)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "댓글이 존재하지 않습니다."));
    }

    private User getUser(Integer userId) {
        return userRepository.findById(userId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "유저가 존재하지 않습니다."));


    }

    private void validateNotBlocked(User other, Integer userId) {
        if (blockRepository.existsBetween(userId, other.getId())) {
            throw new BlockedUserException(other.getId());
        }
    }

    private void validateLoginUser(Comment comment, Integer userId) {
        if (!comment.getUser().getId().equals(userId)) {
            throw new AccessDeniedException("본인이 작성한 댓글만 수정하거나 삭제할 수 있습니다.");
        }
    }

    public Map<Integer, Long> getReplyCounts(List<Integer> parentIds) {

        if (parentIds.isEmpty()) {
            return Map.of();
        }

        List<ReplyCountDto> replyCounts = commentRepository.countRepliesByParentIds(parentIds, CommentStatus.ACTIVE);

        Map<Integer, Long> replyCountMap = new HashMap<>();

        for (ReplyCountDto dto : replyCounts) {
            replyCountMap.put(dto.getParentId(), dto.getReplyCount());
        }

        return replyCountMap;

    }


}
