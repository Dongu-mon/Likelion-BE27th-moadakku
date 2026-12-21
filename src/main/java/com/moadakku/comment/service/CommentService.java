package com.moadakku.comment.service;

import com.moadakku.comment.dto.CommentCreateRequestDto;
import com.moadakku.comment.dto.CommentUpdateRequestDto;
import com.moadakku.comment.dto.ReplyCountDto;
import com.moadakku.comment.entity.Comment;
import com.moadakku.comment.enums.CommentStatus;
import com.moadakku.comment.repository.CommentRepository;
import com.moadakku.post.entity.Post;
import com.moadakku.post.enums.PostStatus;
import com.moadakku.post.repository.PostRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@Transactional(readOnly = true)
public class CommentService {
    private final CommentRepository commentRepository;
    private final PostRepository postRepository;

    public CommentService(CommentRepository commentRepository, PostRepository postRepository) {
        this.commentRepository = commentRepository;
        this.postRepository = postRepository;
    }

    @Transactional
    public Comment createComment(Integer postId, CommentCreateRequestDto dto) {
        Post post = getActivePost(postId);
        Comment comment = new Comment(post, dto.getContent());

        return commentRepository.save(comment);
    }

    @Transactional
    public Comment createReply(Integer parentId, CommentCreateRequestDto dto) {
        Comment parent = getActiveComment(parentId);
        Comment reply = parent.reply(dto.getContent());

        return commentRepository.save(reply);
    }

    public Page<Comment> getComments(Integer postId, Pageable pageable) {
        getActivePost(postId);

        return commentRepository.findAllByPost_IdAndParentIsNullAndStatusOrderByCreatedAtAscIdAsc(
            postId, CommentStatus.ACTIVE, pageable
        );
    }

    public Page<Comment> getReplies(Integer parentId, Pageable pageable) {
        getActiveComment(parentId);

        return commentRepository.findAllByParent_IdAndStatusOrderByCreatedAtAscIdAsc(
            parentId, CommentStatus.ACTIVE, pageable
        );
    }

    @Transactional
    public void updateComment(Integer commentId, CommentUpdateRequestDto dto) {
        Comment comment = getActiveComment(commentId);

        // 작성자 본인 확인 (회원 기능 연동 후 구현)
        comment.edit(dto.getContent());
    }

    @Transactional
    public void deleteComment(Integer commentId) {
        Comment comment = getActiveComment(commentId);

        // 작성자 본인 확인 (회원 기능 연동 후 구현)
        comment.delete();
    }

    private Post getActivePost(Integer postId) {
        return postRepository.findByIdAndStatus(postId, PostStatus.ACTIVE)
            .orElseThrow(() -> new IllegalArgumentException("게시글이 존재하지 않습니다."));
    }

    private Comment getActiveComment(Integer commentId) {
        return commentRepository
            .findByIdAndStatusAndPost_Status(commentId, CommentStatus.ACTIVE, PostStatus.ACTIVE)
            .orElseThrow(() -> new IllegalArgumentException("댓글이 존재하지 않습니다."));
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
