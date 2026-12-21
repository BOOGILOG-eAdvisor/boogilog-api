package com.boogilog.api.roadmap.completion;

import com.boogilog.api.roadmap.completion.dto.CourseCompletionRequest;
import com.boogilog.api.roadmap.completion.dto.CourseCompletionResponse;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** 내가 들은 과목 보기·추가·삭제. 로그인 전까지는 X-User-Id 헤더로 "나"를 받는다. */
@RestController
@RequiredArgsConstructor
public class CourseCompletionController {

    private final CourseCompletionService service;

    @GetMapping("/me/course-completions")
    public List<CourseCompletionResponse> list(@RequestHeader("X-User-Id") Long userId) {
        return service.list(userId);
    }

    @PostMapping("/me/course-completions")
    @ResponseStatus(HttpStatus.CREATED)
    public CourseCompletionResponse add(@RequestHeader("X-User-Id") Long userId,
                                        @Valid @RequestBody CourseCompletionRequest request) {
        return service.add(userId, request);
    }

    @DeleteMapping("/me/course-completions/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@RequestHeader("X-User-Id") Long userId, @PathVariable Long id) {
        service.delete(userId, id);
    }
}
