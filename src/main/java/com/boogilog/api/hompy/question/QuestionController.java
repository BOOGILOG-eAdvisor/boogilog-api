package com.boogilog.api.hompy.question;

import com.boogilog.api.hompy.question.dto.AnswerRequest;
import com.boogilog.api.hompy.question.dto.QuestionListResponse;
import com.boogilog.api.hompy.question.dto.QuestionRequest;
import com.boogilog.api.hompy.question.dto.QuestionResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "질문함", description = "부기홈 주인에게 질문하고 답하기")
@RestController
@RequiredArgsConstructor
public class QuestionController {

    private final QuestionService service;

    @Operation(summary = "질문 목록",
            description = "주인은 전부(status=OPEN 답변 전, ANSWERED 답변함). 다른 사람은 답변 달린 질문과 내가 한 질문만")
    @GetMapping("/users/{userId}/questions")
    public QuestionListResponse list(@PathVariable Long userId,
                                     @RequestParam(required = false) String status,
                                     @RequestHeader(value = "X-User-Id", required = false) Long viewerId) {
        return service.list(userId, viewerId, status);
    }

    @Operation(summary = "질문하기", description = "anonymous=true면 익명. 내 부기홈은 400. 주인에게 알림이 가요")
    @PostMapping("/users/{userId}/questions")
    @ResponseStatus(HttpStatus.CREATED)
    public QuestionResponse ask(@PathVariable Long userId,
                                @RequestHeader("X-User-Id") Long authorId,
                                @Valid @RequestBody QuestionRequest request) {
        return service.ask(userId, authorId, request);
    }

    @Operation(summary = "답변하기 (주인만)", description = "다시 보내면 답변이 고쳐져요. 질문한 사람에게 알림이 가요")
    @PatchMapping("/questions/{questionId}/answer")
    public QuestionResponse answer(@RequestHeader("X-User-Id") Long userId,
                                   @PathVariable Long questionId,
                                   @Valid @RequestBody AnswerRequest request) {
        return service.answer(userId, questionId, request);
    }

    @Operation(summary = "질문 숨기기 (주인만)")
    @PatchMapping("/questions/{questionId}/hide")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void hide(@RequestHeader("X-User-Id") Long userId, @PathVariable Long questionId) {
        service.hide(userId, questionId);
    }
}
