package com.moadakku.post.enums;

import jakarta.persistence.Embeddable;

@Embeddable
public enum PostStatus {
    ACTIVE, HIDDEN, DELETED
}
