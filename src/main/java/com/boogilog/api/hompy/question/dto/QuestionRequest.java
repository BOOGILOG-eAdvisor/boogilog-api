package com.boogilog.api.hompy.question.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** anonymous: 익명으로 질문 (안 보내면 false) */
public record QuestionRequest(
        @NotBlank @Size(max = 500) String content,
        Boolean anonymous
) {
}
