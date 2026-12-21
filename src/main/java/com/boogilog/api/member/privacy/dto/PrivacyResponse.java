package com.boogilog.api.member.privacy.dto;

import com.boogilog.api.member.privacy.PrivacySetting;

public record PrivacyResponse(
        String visibility,
        boolean showStudentNumber,
        boolean showCourseCompletions,
        boolean showProgramPoints
) {
    public static PrivacyResponse from(PrivacySetting s) {
        return new PrivacyResponse(s.getVisibility().name(), s.isShowStudentNumber(),
                s.isShowCourseCompletions(), s.isShowProgramPoints());
    }
}
