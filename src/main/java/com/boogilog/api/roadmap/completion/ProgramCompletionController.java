package com.boogilog.api.roadmap.completion;

import com.boogilog.api.roadmap.completion.dto.ProgramCompletionRequest;
import com.boogilog.api.roadmap.completion.dto.ProgramCompletionResponse;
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

/** 내가 한 비교과 보기·추가·삭제 */
@RestController
@RequiredArgsConstructor
public class ProgramCompletionController {

    private final ProgramCompletionService service;

    @GetMapping("/me/program-completions")
    public List<ProgramCompletionResponse> list(@RequestHeader("X-User-Id") Long userId) {
        return service.list(userId);
    }

    @PostMapping("/me/program-completions")
    @ResponseStatus(HttpStatus.CREATED)
    public ProgramCompletionResponse add(@RequestHeader("X-User-Id") Long userId,
                                         @Valid @RequestBody ProgramCompletionRequest request) {
        return service.add(userId, request);
    }

    @DeleteMapping("/me/program-completions/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@RequestHeader("X-User-Id") Long userId, @PathVariable Long id) {
        service.delete(userId, id);
    }
}
