package com.moadakku.post.entity;

import com.moadakku.common.entity.BaseEntity;
import com.moadakku.post.enums.PostStatus;
import com.moadakku.user.entity.User;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.DynamicUpdate;

import java.util.ArrayList;
import java.util.List;

@Getter
@NoArgsConstructor
@DynamicUpdate
@Entity(name = "Post")
public class Post extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne
    @JoinColumn(name = "user_id")
    private User user;

    private String content;

    @Enumerated(EnumType.STRING)
    private PostStatus status;

    @OneToMany(mappedBy = "post")
    private List<PostLike> postLikes = new ArrayList<>();

    public void update(String content) {
        this.content = content;
    }

    public void delete() {
        this.status = PostStatus.DELETED;
    }

    public Post(User user, String content, PostStatus status) {
        this.user = user;
        this.content = content;
        this.status = status;
    }

    public boolean isOwnedBy(Integer userId) {
        return user != null && user.getId().equals(userId);
    }

    public void hide() {
        this.status = PostStatus.HIDDEN;
    }
}
