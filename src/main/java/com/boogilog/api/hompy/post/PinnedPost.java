package com.boogilog.api.hompy.post;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 고정 글 (ERD pinned_posts). slot 1~3, 본인 게시글만.
 */
@Entity
@Table(name = "pinned_posts")
@IdClass(PinnedPost.Key.class)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PinnedPost {

    @Id
    private Long userId;

    /** DB(MySQL)는 tinyint */
    @Id
    @Column(columnDefinition = "tinyint")
    private Integer slot;

    @Column(nullable = false)
    private Long postId;

    public PinnedPost(Long userId, Integer slot, Long postId) {
        this.userId = userId;
        this.slot = slot;
        this.postId = postId;
    }

    @Getter
    @NoArgsConstructor
    @AllArgsConstructor
    @EqualsAndHashCode
    public static class Key implements Serializable {
        private Long userId;
        private Integer slot;
    }
}
