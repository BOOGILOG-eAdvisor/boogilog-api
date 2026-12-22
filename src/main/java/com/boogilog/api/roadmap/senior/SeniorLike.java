package com.boogilog.api.roadmap.senior;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Immutable;

/** 미니홈피 좋아요를 세기만 한다 (ERD homepage_likes). 좋아요 누르기 API 는 윤경 담당 */
@Entity
@Immutable
@Table(name = "homepage_likes")
@IdClass(SeniorLike.Key.class)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SeniorLike {

    @Id
    private Long likerUserId;
    @Id
    private Long ownerUserId;
    @Column(nullable = false)
    private LocalDateTime createdAt;

    @Getter
    @NoArgsConstructor
    @AllArgsConstructor
    @EqualsAndHashCode
    public static class Key implements Serializable {
        private Long likerUserId;
        private Long ownerUserId;
    }
}
