package com.boogilog.api.hompy.goal;

import com.boogilog.api.hompy.goal.dto.GoalRequest;
import com.boogilog.api.hompy.goal.dto.GoalResponse;
import com.boogilog.api.hompy.goal.dto.GoalUpdateRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "목표", description = "부기홈 목표·마감일·진행률")
@RestController
@RequiredArgsConstructor
public class GoalController {

    private final GoalService service;

    @Operation(summary = "목표 목록", description = "다른 사람은 공개 설정 '목표' 항목이 허락할 때만 보여요 (아니면 빈 배열)")
    @GetMapping("/users/{userId}/goals")
    public List<GoalResponse> list(@PathVariable Long userId,
                                   @RequestHeader(value = "X-User-Id", required = false) Long viewerId) {
        return service.list(userId, viewerId);
    }

    @Operation(summary = "목표 만들기", description = "최대 10개")
    @PostMapping("/me/goals")
    @ResponseStatus(HttpStatus.CREATED)
    public GoalResponse create(@RequestHeader("X-User-Id") Long userId, @Valid @RequestBody GoalRequest request) {
        return service.create(userId, request);
    }

    @Operation(summary = "목표 고치기", description = "진행률만 바꿀 때는 {\"progress\": 80}")
    @PatchMapping("/goals/{goalId}")
    public GoalResponse update(@RequestHeader("X-User-Id") Long userId, @PathVariable Long goalId,
                               @Valid @RequestBody GoalUpdateRequest request) {
        return service.update(userId, goalId, request);
    }

    @Operation(summary = "목표 삭제")
    @DeleteMapping("/goals/{goalId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@RequestHeader("X-User-Id") Long userId, @PathVariable Long goalId) {
        service.delete(userId, goalId);
    }
}
