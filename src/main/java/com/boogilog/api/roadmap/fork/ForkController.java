package com.boogilog.api.roadmap.fork;

import com.boogilog.api.roadmap.fork.dto.ForkDetailResponse;
import com.boogilog.api.roadmap.fork.dto.ForkRequest;
import com.boogilog.api.roadmap.fork.dto.ForkResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class ForkController {

    private final ForkService service;

    /** 선배 로드맵을 내 이수 현황에 맞게 다시 짜서 내 로드맵으로 저장 */
    @PostMapping("/roadmaps/{roadmapId}/fork")
    @ResponseStatus(HttpStatus.CREATED)
    public ForkResponse fork(@RequestHeader("X-User-Id") Long userId, @PathVariable Long roadmapId,
                             @Valid @RequestBody ForkRequest request) {
        return service.fork(userId, roadmapId, request);
    }

    /** Fork 비교: 원본 vs 내 것 */
    @GetMapping("/forks/{forkId}")
    public ForkDetailResponse detail(@RequestHeader("X-User-Id") Long userId, @PathVariable Long forkId) {
        return service.detail(userId, forkId);
    }
}
