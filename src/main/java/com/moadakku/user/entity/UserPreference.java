package com.moadakku.user.entity;

import com.moadakku.common.entity.BaseEntity;
import com.moadakku.color.entity.Color;
import com.moadakku.theme.entity.Theme;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

// 회원의 선호 색상·테마. 회원마다 한 행만 있다
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "user_preference")
public class UserPreference extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "color_id", nullable = false)
    private Color color;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "theme_id", nullable = false)
    private Theme theme;

    public UserPreference(User user, Color color, Theme theme) {
        this.user = user;
        this.color = color;
        this.theme = theme;
    }

    public void change(Color color, Theme theme) {
        this.color = color;
        this.theme = theme;
    }
}
