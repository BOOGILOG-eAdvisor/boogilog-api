package com.boogilog.api.hompy.question.dto;

import java.util.List;

/** openCount: 답변 전 질문 수 (주인에게만 숫자, 다른 사람에게는 0) */
public record QuestionListResponse(long openCount, List<QuestionResponse> items) {
}
