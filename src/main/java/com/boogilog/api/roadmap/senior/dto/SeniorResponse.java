package com.boogilog.api.roadmap.senior.dto;

import com.boogilog.api.roadmap.senior.SeniorPicker;
import java.util.List;

/**
 * GET /seniors 한 줄 (API 명세 v0.2). 같은 진로 → 비슷한 진로 → 같은 트랙 순.
 * reason 은 화면에 그대로 띄울 추천 이유. 학번·성적은 절대 넣지 않는다.
 * canFork=false 면 미니홈피만 공개했거나 대표 로드맵이 없는 선배라 roadmapId·roadmapTitle 이 null.
 */
public record SeniorResponse(Long userId, String displayName, String avatarKey, Integer grade, List<String> tracks,
                             String career, SeniorPicker.Match match, long likeCount, long visitCount, boolean canFork,
                             Long roadmapId, String roadmapTitle, String reason) {
}
