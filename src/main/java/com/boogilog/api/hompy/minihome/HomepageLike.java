package com.boogilog.api.hompy.minihome;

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

/**
 * 미니홈피 좋아요 (ERD homepage_likes). 한 사람이 한 미니홈피에 1번만.
 */
@Entity
@Table(name = "homepage_likes")
@IdClass(HomepageLike.Key.class)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class HomepageLike {

    @Id
    private Long likerUserId;

    @Id
    private Long ownerUserId;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public HomepageLike(Long likerUserId, Long ownerUserId) {
        this.likerUserId = likerUserId;
        this.ownerUserId = ownerUserId;
    }

    @NoArgsConstructor
    @EqualsAndHashCode
    public static class Key implements Serializable {
        private Long likerUserId;
        private Long ownerUserId;

        public Key(Long likerUserId, Long ownerUserId) {
            this.likerUserId = likerUserId;
            this.ownerUserId = ownerUserId;
        }
    }
}
