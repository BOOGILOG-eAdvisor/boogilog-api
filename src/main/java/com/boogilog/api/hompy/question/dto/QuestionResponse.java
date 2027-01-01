package com.boogilog.api.hompy.question.dto;

import java.time.LocalDateTime;

/**
 * 질문 한 개.
 * - authorName: 익명이면 "익명", 아니면 질문한 사람 이름. authorUserId는 익명이면 null
 * - mine: 보는 사람이 쓴 질문인지 (답변 전이어도 내 질문은 보여서 "답변 기다리는 중" 표시용)
 */
public record QuestionResponse(
        Long id,
        String content,
        boolean anonymous,
        String authorName,
        Long authorUserId,
        String answer,
        boolean answered,
        boolean mine,
        LocalDateTime answeredAt,
        LocalDateTime createdAt
) {
}
