package com.boogilog.api.roadmap.senior.dto;

import java.util.List;

/**
 * GET /seniors 한 줄. 진로가 비슷한 순. careerMatched=false 면 트랙만 같은 선배.
 * reason 은 화면에 그대로 띄울 추천 이유. 학번·성적은 절대 넣지 않는다.
 */
public record SeniorResponse(Long userId, String displayName, String avatarKey, Integer currentGrade,
                             List<Track> tracks, String desiredCareer, Long roadmapId, String roadmapTitle,
                             long likes, long visits, boolean careerMatched, String reason) {

    public record Track(String unitId, String name) {
    }
}
