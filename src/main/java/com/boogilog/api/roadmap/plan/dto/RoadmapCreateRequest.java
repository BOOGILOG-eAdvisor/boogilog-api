package com.boogilog.api.roadmap.plan.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * POST /me/roadmaps
 * mode: EMPTY = 들은 과목만 놓인 빈 로드맵 / RECOMMENDED(기본값) = 남은 학기까지 자동으로 채운 초기 로드맵
 * track1Id·track2Id 를 비우면 내가 고른 1·2트랙(student_tracks)을 쓴다. 트랙 추천 결과로 바로 만들어 볼 때 넣으면 됨.
 */
public record RoadmapCreateRequest(
        @NotBlank @Size(max = 120) String title,
        Mode mode,
        @Size(max = 16) String track1Id,
        @Size(max = 16) String track2Id,
        @Size(max = 2000) String postgradPlan) {

    public enum Mode { EMPTY, RECOMMENDED }
}
