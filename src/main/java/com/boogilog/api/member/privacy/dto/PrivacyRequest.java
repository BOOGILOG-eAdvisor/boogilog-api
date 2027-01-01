package com.boogilog.api.member.privacy.dto;

import com.boogilog.api.member.privacy.DisplayNameMode;
import com.boogilog.api.member.privacy.FieldScope;
import com.boogilog.api.member.privacy.Visibility;
import jakarta.validation.constraints.NotNull;
import java.util.Map;

/**
 * 공개 설정 저장.
 * - visibility: PRIVATE(나만 보기) / HOMEPAGE(부기홈 공개) / FORK(부기홈 공개 + 로드맵 가져가기 허용)
 * - showStudentNumber 등 세 칸: v1 칸. 안 보내면 false
 * - v2 칸 (안 보내면 그대로):
 *   displayNameMode: REAL / NICK / ANON
 *   fieldVisibility: {"student_number":"TRACK", "track":"ALL", "roadmap":"ALL", "program_points":"ME",
 *                     "goal":"ALL", "post":"ALL", "home":"ALL"} 값은 ALL / TRACK / ME. 보낸 키만 바뀜.
 *                     home=TRACK이면 같은 트랙 학생만 부기홈을 볼 수 있다. grade(성적)는 항상 ME
 *   smallGroupGuard: 소수 조합 보호
 */
public record PrivacyRequest(
        @NotNull Visibility visibility,
        Boolean showStudentNumber,
        Boolean showCourseCompletions,
        Boolean showProgramPoints,
        DisplayNameMode displayNameMode,
        Map<String, FieldScope> fieldVisibility,
        Boolean smallGroupGuard
) {
}
