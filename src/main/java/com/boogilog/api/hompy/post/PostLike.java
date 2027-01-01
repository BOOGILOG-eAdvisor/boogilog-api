package com.boogilog.api.hompy.post;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

/** 게시글 좋아요 (ERD post_likes). 한 사람이 한 글에 1번 */
@Entity
@Table(name = "post_likes")
@IdClass(PostLike.Key.class)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PostLike {

    @Id
    private Long userId;

    @Id
    private Long postId;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public PostLike(Long userId, Long postId) {
        this.userId = userId;
        this.postId = postId;
    }

    @NoArgsConstructor
    @EqualsAndHashCode
    public static class Key implements Serializable {
        private Long userId;
        private Long postId;

        public Key(Long userId, Long postId) {
            this.userId = userId;
            this.postId = postId;
        }
    }
}
