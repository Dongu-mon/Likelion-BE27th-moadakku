package com.moadakku.comment.entity;

import com.moadakku.comment.enums.CommentStatus;
import com.moadakku.common.entity.BaseEntity;
import com.moadakku.post.entity.Post;
import com.moadakku.user.entity.User;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.DynamicUpdate;

@Entity
@DynamicUpdate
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

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    public Comment(Post post, String content, User user) {
        this.post = post;
        this.content = content;
        this.user = user;

    }


    public void edit(String editContent) {
        this.content = editContent;
    }

    public void delete() {
        this.status = CommentStatus.DELETED;
    }

    public Comment reply(String content, User user) {

        if (this.parent != null) {
            throw new IllegalStateException("대댓글에는 답글을 작성할 수 없습니다.");
        }

        Comment reply = new Comment(this.post, content, user);
        reply.parent = this;

        return reply;

    }

    public void hide() {
        this.status = CommentStatus.HIDDEN;
    }


}
