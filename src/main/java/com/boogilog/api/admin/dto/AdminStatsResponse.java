package com.boogilog.api.admin.dto;

import java.time.LocalDate;
import java.util.List;

/**
 * 관리자 대시보드 한 화면.
 * - since: 기간 시작일 (range=ALL 이면 null)
 * - combos: 트랙 조합별 둘러본 학생 수(viewed, TRACK_COMBO_VIEW 기록) vs 실제 선택한 학생 수(chosen, student_tracks)
 * - topCourses: 로드맵에 많이 넣은 과목 (넣은 학생 수)
 * - roadmaps: 추천 로드맵 후보 (대표 로드맵, 가져간 수 많은 순)
 */
public record AdminStatsResponse(
        String range,
        LocalDate since,
        Kpis kpis,
        List<Combo> combos,
        List<TopCourse> topCourses,
        List<RecommendedRoadmap> roadmaps) {

    /**
     * students: 기간 안에 가입한 학생 / totalStudents: 전체 학생
     * roadmapStudents: 기간 안에 로드맵을 만든 학생, roadmapRate: totalStudents 대비 %
     * forks / forksPrevious: 기간·바로 앞 기간에 선배 로드맵 가져간 수 (ALL 이면 previous null)
     * posts, aiSummaryRate: 게시글 수, AI 요약 완료 %
     */
    public record Kpis(long students, long totalStudents, long roadmapStudents, int roadmapRate,
                       long forks, Long forksPrevious, long posts, int aiSummaryRate) {
    }

    public record Combo(String track1Id, String track1, String track2Id, String track2, long viewed, long chosen) {
    }

    public record TopCourse(int rank, String courseCode, String courseName, long students) {
    }

    public record RecommendedRoadmap(long roadmapId, long userId, String ownerName, String career,
                                     List<String> tracks, long forks, String badge) {
    }
}
