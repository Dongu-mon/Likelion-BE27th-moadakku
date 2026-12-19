package com.moadakku.post.domain;

import jakarta.persistence.Embeddable;

@Embeddable
public enum PostStatus {
    ACTIVE, HIDDEN, DELETED
}
