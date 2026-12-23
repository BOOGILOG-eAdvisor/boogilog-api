package com.boogilog.api.member.privacy.dto;

import com.boogilog.api.member.privacy.Visibility;
import jakarta.validation.constraints.NotNull;

/**
 * 공개 설정 저장. visibility: PRIVATE / HOMEPAGE / FORK
 * 나머지 세 칸은 안 보내면 false(비공개).
 */
public record PrivacyRequest(
        @NotNull Visibility visibility,
        Boolean showStudentNumber,
        Boolean showCourseCompletions,
        Boolean showProgramPoints
) {
}
