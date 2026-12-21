package com.boogilog.api.roadmap.graduation;

import com.boogilog.api.roadmap.graduation.dto.AcademicSummaryResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class AcademicSummaryController {

    private final AcademicSummaryService service;

    /** GET /me/academic-summary : 내 학업 현황 (남은 학점 포함) */
    @GetMapping("/me/academic-summary")
    public AcademicSummaryResponse summary(@RequestHeader("X-User-Id") Long userId) {
        return service.summarize(userId);
    }
}
