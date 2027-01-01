package com.boogilog.api.hompy.question;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

/**
 * 질문함 (data 07 questions). 익명이어도 질문한 사람(authorUserId)은 저장하고 화면에만 숨긴다.
 */
@Entity
@Table(name = "questions")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Question {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 질문 받은 부기홈 주인 */
    @Column(nullable = false)
    private Long ownerUserId;

    @Column(nullable = false)
    private Long authorUserId;

    @Column(nullable = false)
    private boolean anonymous;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String content;

    @Column(columnDefinition = "TEXT")
    private String answer;

    private LocalDateTime answeredAt;

    /** 주인이 숨김 */
    @Column(nullable = false)
    private boolean hidden;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public Question(Long ownerUserId, Long authorUserId, boolean anonymous, String content) {
        this.ownerUserId = ownerUserId;
        this.authorUserId = authorUserId;
        this.anonymous = anonymous;
        this.content = content;
    }

    public boolean isAnswered() {
        return answer != null;
    }

    public void answer(String answer) {
        this.answer = answer;
        this.answeredAt = LocalDateTime.now();
    }

    public void hide() {
        this.hidden = true;
    }
}
