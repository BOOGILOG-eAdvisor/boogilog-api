package com.boogilog.api.roadmap.career;

import com.boogilog.api.roadmap.career.dto.CareerResponse;
import com.boogilog.api.roadmap.career.dto.CareerSuggestionRequest;
import com.boogilog.api.roadmap.career.dto.CareerSuggestionResponse;
import com.boogilog.api.roadmap.career.dto.PopularCareerResponse;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 진로 고르기: 트랙별 진로 목록, 선배들이 많이 고른 진로, 키워드로 자동 추천. 온보딩용이라 X-User-Id 없이도 된다 */
@RestController
@RequestMapping("/careers")
@RequiredArgsConstructor
public class CareerController {

    private final CareerService service;

    /** GET /careers?unitId=T038 : 목표양성인력 먼저, 그다음 진출 분야 */
    @GetMapping
    public List<CareerResponse> careers(@RequestHeader(value = "X-User-Id", required = false) Long userId,
                                        @RequestParam(required = false) String unitId) {
        return service.careers(userId, unitId);
    }

    /** GET /careers/popular?unitId=T038&scope=TRACK|DEPARTMENT : 많이 고른 순 */
    @GetMapping("/popular")
    public List<PopularCareerResponse> popular(@RequestHeader(value = "X-User-Id", required = false) Long userId,
                                               @RequestParam(required = false) String unitId,
                                               @RequestParam(defaultValue = "TRACK") CareerScope scope) {
        return service.popular(userId, unitId, scope);
    }

    /** POST /careers/suggestions */
    @PostMapping("/suggestions")
    public CareerSuggestionResponse suggest(@RequestHeader(value = "X-User-Id", required = false) Long userId,
                                            @Valid @RequestBody CareerSuggestionRequest request) {
        return service.suggest(userId, request);
    }
}
