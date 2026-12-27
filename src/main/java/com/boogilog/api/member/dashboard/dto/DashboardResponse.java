package com.boogilog.api.member.dashboard.dto;

import com.boogilog.api.member.me.dto.MeResponse;
import com.boogilog.api.roadmap.graduation.CreditAnalyzer;
import com.boogilog.api.roadmap.school.dto.ProgramResponse;
import com.boogilog.api.roadmap.senior.dto.SeniorResponse;
import java.util.List;

/**
 * GET /me/dashboard: 메인 화면 블록을 한 번에.
 * 블록 하나가 실패해도(예: 프로필 없음) 화면 전체는 뜨도록 그 블록만 null 또는 빈 배열이 되고, 이유는 notes에 적는다.
 */
public record DashboardResponse(
        MeResponse me,
        Academic academic,
        Programs programs,
        List<SeniorResponse> seniors,
        List<String> notes
) {
    /** 학업 현황 요약 (전체는 GET /me/academic-summary) */
    public record Academic(
            String track1,
            String track2,
            Double requiredCredits,
            double earnedCredits,
            Double remainingCredits,
            Double gpa,
            double maxGpa,
            List<CreditAnalyzer.MissingCourse> missingRequiredCourses
    ) {
    }

    /**
     * 비교과 알림: 남은 비교과 포인트 + 관심사에 맞는 비교과 최대 3개.
     * 학교 가이드북 기준이라 지금 모집 중인지는 알 수 없다 (각 항목의 recruitmentStatus 참고).
     */
    public record Programs(
            double recognizedPoints,
            Double requiredPoints,
            Double remainingPoints,
            List<ProgramAlert> items
    ) {
    }

    /** reason: 화면에 그대로 띄울 추천 이유 */
    public record ProgramAlert(ProgramResponse program, String reason) {
    }
}
