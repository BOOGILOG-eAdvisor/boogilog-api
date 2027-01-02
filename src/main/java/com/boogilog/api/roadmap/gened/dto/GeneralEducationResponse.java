package com.boogilog.api.roadmap.gened.dto;

import java.util.List;

/**
 * GET /me/general-education 응답.
 * current = 이수 완료(COMPLETED) 과목만, planned = 수강 중 + 대표(또는 지정) 로드맵의 계획 과목까지 넣은 예상치.
 * supported=false 면 18학번 이전 등 규칙이 없어 계산하지 않음 (current/planned 는 null).
 */
public record GeneralEducationResponse(
        boolean supported, String ruleId, String ruleLabel, Integer admissionYear, String exception,
        Evaluation current, Evaluation planned, List<String> notes) {

    public record Evaluation(
            List<GroupStatus> requiredGroups, double requiredCredits, Double requiredCreditsMin,
            List<AreaStatus> areas, int areasDone, int areasMin,
            double distributionCredits, Double distributionCreditsMin,
            double flexibleCredits, double totalCredits, double totalCreditsMin,
            List<String> reviewCourses, List<String> shortfalls, boolean passed, boolean provisional) {
    }

    /** 교필 한 칸. doneBy = 충족시킨 과목 이름 */
    public record GroupStatus(String id, String label, boolean done, String doneBy, List<Option> options) {
    }

    public record Option(String code, String name, double credits) {
    }

    /** 선필교 영역 하나 */
    public record AreaStatus(String code, String name, boolean done, double credits, List<String> courses) {
    }
}
