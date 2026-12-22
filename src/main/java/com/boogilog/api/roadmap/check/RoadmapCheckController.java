package com.boogilog.api.roadmap.check;

import com.boogilog.api.roadmap.check.dto.RoadmapCheckResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class RoadmapCheckController {

    private final RoadmapCheckService service;

    /** GET /roadmaps/{id}/check : 개설 학기·학점 한도·선수과목·비교과·중복·졸업요건 경고 목록 */
    @GetMapping("/roadmaps/{roadmapId}/check")
    public RoadmapCheckResponse check(@RequestHeader("X-User-Id") Long userId, @PathVariable Long roadmapId) {
        return service.check(userId, roadmapId);
    }
}
