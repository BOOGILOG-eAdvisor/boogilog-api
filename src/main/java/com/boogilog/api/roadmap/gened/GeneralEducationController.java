package com.boogilog.api.roadmap.gened;

import com.boogilog.api.roadmap.gened.dto.GeneralEducationCourseResponse;
import com.boogilog.api.roadmap.gened.dto.GeneralEducationResponse;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class GeneralEducationController {

    private final GeneralEducationService service;

    /** GET /general-education/courses : 교양 과목 목록 (로그인 없이 가능) */
    @GetMapping("/general-education/courses")
    public List<GeneralEducationCourseResponse> courses(
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String area,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "false") boolean recommendableOnly) {
        return service.courses(category, area, keyword, recommendableOnly);
    }

    /** GET /me/general-education : 내 교양 졸업요건 (학번별). roadmapId 가 없으면 대표 로드맵 기준 예상치 */
    @GetMapping("/me/general-education")
    public GeneralEducationResponse status(@RequestHeader("X-User-Id") Long userId,
                                           @RequestParam(required = false) Long roadmapId) {
        return service.status(userId, roadmapId);
    }
}
