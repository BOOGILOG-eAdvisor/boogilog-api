package com.boogilog.api.roadmap.graduation.dto;

import com.boogilog.api.roadmap.graduation.CreditAnalyzer.Bucket;
import com.boogilog.api.roadmap.graduation.CreditAnalyzer.MissingCourse;
import java.util.List;

/**
 * GET /me/academic-summary 응답. API 명세 v0.1 의 이름을 그대로 쓰고,
 * 남은 학점(remaining)과 트랙별 이수구분 세부(details), 계산 메모(notes)를 더했다.
 * required 가 null 이면 "확인된(VERIFIED) 졸업요건이 없어 계산하지 않음" 이라는 뜻.
 */
public record AcademicSummaryResponse(
        String track1, String track2,
        Double requiredCredits, double earnedCredits, Double remainingCredits, double appliedCredits,
        Double gpa, Double majorGpa, double maxGpa,
        CreditCategory major,
        List<CreditCategory> creditCategories,
        double unassignedCredits,
        List<MissingCourse> missingRequiredCourses,
        double earnedTotal, double recognizedThisSemester, double carryOver, double recognizedTotal,
        Double requiredExtracurricularPoints,
        List<String> notes) {

    public record CreditCategory(String name, String unitId, double earned, Double required, Double remaining,
                                 List<Bucket> details) {
    }
}
