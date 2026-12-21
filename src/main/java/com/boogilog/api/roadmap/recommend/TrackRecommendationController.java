package com.boogilog.api.roadmap.recommend;

import com.boogilog.api.roadmap.recommend.dto.TrackRecommendationRequest;
import com.boogilog.api.roadmap.recommend.dto.TrackRecommendationResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class TrackRecommendationController {

    private final TrackRecommendationService service;

    /**
     * POST /recommendations/tracks
     * X-User-Id 가 있으면 저장된 이수 내역의 성적도 같이 본다. 없으면(회원가입 전 온보딩) 요청 값만으로 추천.
     */
    @PostMapping("/recommendations/tracks")
    public TrackRecommendationResponse recommend(@RequestHeader(value = "X-User-Id", required = false) Long userId,
                                                 @Valid @RequestBody TrackRecommendationRequest request) {
        return service.recommend(userId, request);
    }
}
