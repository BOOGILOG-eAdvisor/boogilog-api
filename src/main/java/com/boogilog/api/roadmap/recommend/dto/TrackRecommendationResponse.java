package com.boogilog.api.roadmap.recommend.dto;

import com.boogilog.api.roadmap.recommend.RecommendScope;
import com.boogilog.api.roadmap.school.DataStatus;
import java.util.List;

/**
 * byGrades = 성적 기반 "잘하는 트랙", byCareer = 진로 기반 "되고 싶은 트랙".
 * combination = 두 결과를 합친 1·2트랙 제안. seniors = 제안한 트랙에서 진로가 비슷한 선배 (미니홈피를 공개한 선배만).
 * preparing = 희망 진로와 맞지만 교육과정 자료가 아직 없는 트랙 (dataStatus UNSUPPORTED). 조합에는 넣지 않는다.
 * combos = 관심 분야·흥미유형·같은 진로 선배·들은 과목 점수로 고른 1·2트랙 조합 최대 3개 (ComboScorer).
 * scope = 실제로 추천한 범위. notice = 범위를 바꿨거나 자료가 없을 때 화면에 띄울 안내 (없으면 null).
 */
public record TrackRecommendationResponse(List<Item> byGrades, List<Item> byCareer, Combination combination,
                                          List<Senior> seniors, List<Item> preparing, List<Combo> combos,
                                          RecommendScope scope, String notice) {

    /** score = 두 트랙 점수의 평균. 맞는 트랙이 하나뿐이면 track2 는 null */
    public record Combo(int score, TrackScore track1, TrackScore track2, String reason) {
    }

    /** seniorRate = 같은 진로 선배 중 이 트랙을 고른 비율(%). matched… = 나와 맞은 항목 (없으면 빈 목록) */
    public record TrackScore(String unitId, String name, String department, int score, List<String> matchedInterests,
                             List<String> matchedHolland, int seniorRate, List<String> matchedCourses) {
    }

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
