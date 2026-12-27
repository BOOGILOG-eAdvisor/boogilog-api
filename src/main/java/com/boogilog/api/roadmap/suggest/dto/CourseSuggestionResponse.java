package com.boogilog.api.roadmap.suggest.dto;

import java.util.List;
import java.util.Set;

/**
 * GET /roadmaps/{id}/course-suggestions
 * remainingCredits = 졸업학점(130)에서 들은·듣는 중·계획한 과목을 뺀 학점 (빈칸은 아직 안 고른 것이라 남은 학점에 들어감)
 * freeCredits      = 그중 교양·트랙 요건에 쓰고도 남아서 듣고 싶은 과목으로 채워도 되는 학점
 * message          = 화면에 그대로 띄울 안내
 */
public record CourseSuggestionResponse(Double remainingCredits, Double freeCredits, String message,
                                       List<Course> courses) {

    /** category 는 내 트랙 과목일 때만 (전필·전기·전선), 다른 트랙 과목이면 null. semesters = 최근 해에 열린 학기 */
    public record Course(String courseCode, String name, double credits, String unitId, String track,
                         String category, Set<Integer> semesters, String reason) {
    }
}
