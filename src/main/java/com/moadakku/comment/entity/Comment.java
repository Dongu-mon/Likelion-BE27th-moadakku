package com.moadakku.comment.entity;

import com.moadakku.comment.enums.CommentStatus;
import com.moadakku.common.entity.BaseEntity;
import com.moadakku.post.entity.Post;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Getter
@NoArgsConstructor
public class Comment extends BaseEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(nullable = false, length = 300)
    private String content;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private CommentStatus status = CommentStatus.ACTIVE;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "post_id", nullable = false)
    private Post post;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "parent_id")
    private Comment parent;

    public Comment(Post post, String content) {
        this.post = post;
        this.content = content;
    }


    public void edit(String editContent) {
        this.content = editContent;
    }

    public void delete() {
        this.status = CommentStatus.DELETED;
    }

    public Comment reply(String content) {

        if (this.parent != null) {
            throw new IllegalStateException("대댓글에는 답글을 작성할 수 없습니다.");
        }

        Comment reply = new Comment(this.post, content);
        reply.parent = this;
        return reply;

    }


}
