package com.boogilog.api.roadmap.suggest;

import com.boogilog.api.roadmap.suggest.dto.CourseSuggestionResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class CourseSuggestionController {

    private final CourseSuggestionService service;

    /** GET /roadmaps/{id}/course-suggestions?keyword=인공지능&limit=10 : 남은 졸업학점에 들을 과목 추천 */
    @GetMapping("/roadmaps/{roadmapId}/course-suggestions")
    public CourseSuggestionResponse suggest(@RequestHeader("X-User-Id") Long userId, @PathVariable Long roadmapId,
                                            @RequestParam(required = false) String keyword,
                                            @RequestParam(defaultValue = "10") int limit) {
        return service.suggest(userId, roadmapId, keyword, limit);
    }
}
