package com.boogilog.api.roadmap.recommend.dto;

import com.boogilog.api.roadmap.school.DataStatus;
import java.util.List;

/**
 * byGrades = 성적 기반 "잘하는 트랙", byCareer = 진로 기반 "되고 싶은 트랙".
 * combination = 두 결과를 합친 1·2트랙 제안. seniors = 제안한 트랙에서 진로가 비슷한 선배 (미니홈피를 공개한 선배만).
 * preparing = 희망 진로와 맞지만 교육과정 자료가 아직 없는 트랙 (dataStatus UNSUPPORTED). 조합에는 넣지 않는다.
 */
public record TrackRecommendationResponse(List<Item> byGrades, List<Item> byCareer, Combination combination,
                                          List<Senior> seniors, List<Item> preparing) {

    public record Item(String unitId, String name, int score, String reason, DataStatus dataStatus) {

        /** 교육과정 자료가 있는 트랙 */
        public Item(String unitId, String name, int score, String reason) {
            this(unitId, name, score, reason, DataStatus.SUPPORTED);
        }
    }

    public record TrackRef(String unitId, String name) {
    }

    /** type: COMBINE(다름) / SAME(같음) / CAREER_ONLY / GRADES_ONLY / NONE */
    public record Combination(String type, TrackRef track1, TrackRef track2, String message) {
    }

    public record Senior(Long userId, String displayName, String unitId) {
    }
}
