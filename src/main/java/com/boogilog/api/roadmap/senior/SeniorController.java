package com.boogilog.api.roadmap.senior;

import com.boogilog.api.roadmap.senior.dto.SeniorResponse;
import com.boogilog.api.roadmap.senior.dto.SeniorRoadmapResponse;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class SeniorController {

    private final SeniorService service;

    /** GET /seniors?unitId=T038&career=백엔드 : 비우면 내 1·2트랙과 내 희망 진로로 찾는다 */
    @GetMapping("/seniors")
    public List<SeniorResponse> seniors(@RequestHeader(value = "X-User-Id", required = false) Long userId,
                                        @RequestParam(required = false) String unitId,
                                        @RequestParam(required = false) String career) {
        return service.recommend(userId, unitId, career);
    }

    /** GET /users/{userId}/roadmap : 공개 설정이 FORK 인 선배의 대표 로드맵 */
    @GetMapping("/users/{ownerId}/roadmap")
    public SeniorRoadmapResponse roadmap(@RequestHeader("X-User-Id") Long userId, @PathVariable Long ownerId) {
        return service.primaryRoadmap(userId, ownerId);
    }
}
