package com.boogilog.api.roadmap.school.dto;

import com.boogilog.api.roadmap.school.DeliveryMode;
import com.boogilog.api.roadmap.school.ExtracurricularProgram;

/**
 * 비교과 검색 결과. points 는 안내 글자 그대로("10~50"), minPoints·maxPoints 는 숫자.
 * deliveryMode 는 ONLINE·OFFLINE·MIXED, 확인 안 됐으면 null.
 * 가이드북 정보라서 지금 모집 중인지는 알 수 없다 (recruitmentStatus).
 */
public record ProgramResponse(String programId, String name, String category, String activityType, String period,
                              String points, Integer minPoints, Integer maxPoints, String note,
                              String recruitmentStatus, DeliveryMode deliveryMode) {

    public static ProgramResponse of(ExtracurricularProgram p) {
        ExtracurricularProgram.Points points = p.points().orElse(null);
        return new ProgramResponse(p.getProgramId(), p.getProgramName(), p.getSupportArea(), p.getActivityType(),
                p.getOperatingPeriod(), p.getPointsGuide(), points == null ? null : points.min(),
                points == null ? null : points.max(), p.getNotes(), p.getRecruitmentStatus(), p.getDeliveryMode());
    }
}
