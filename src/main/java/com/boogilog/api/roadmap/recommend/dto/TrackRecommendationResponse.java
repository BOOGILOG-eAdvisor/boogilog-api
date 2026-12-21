package com.boogilog.api.roadmap.recommend.dto;

import java.util.List;

/**
 * byGrades = 성적 기반 "잘하는 트랙", byCareer = 진로 기반 "되고 싶은 트랙".
 * combination = 두 결과를 합친 1·2트랙 제안. seniors 는 선배 추천(#3) 작업 때 채운다.
 */
public record TrackRecommendationResponse(List<Item> byGrades, List<Item> byCareer, Combination combination,
                                          List<Senior> seniors) {

    public record Item(String unitId, String name, int score, String reason) {
    }

    public record TrackRef(String unitId, String name) {
    }

    /** type: COMBINE(다름) / SAME(같음) / CAREER_ONLY / GRADES_ONLY / NONE */
    public record Combination(String type, TrackRef track1, TrackRef track2, String message) {
    }

    public record Senior(Long userId, String displayName, String unitId) {
    }
}
