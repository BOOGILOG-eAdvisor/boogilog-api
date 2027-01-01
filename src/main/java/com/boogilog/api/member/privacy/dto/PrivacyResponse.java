package com.boogilog.api.member.privacy.dto;

import com.boogilog.api.member.privacy.FieldScope;
import com.boogilog.api.member.privacy.PrivacySetting;
import java.util.Map;

public record PrivacyResponse(
        String visibility,
        boolean showStudentNumber,
        boolean showCourseCompletions,
        boolean showProgramPoints,
        String displayNameMode,
        Map<String, FieldScope> fieldVisibility,
        boolean smallGroupGuard
) {
    public static PrivacyResponse from(PrivacySetting s) {
        return new PrivacyResponse(s.getVisibility().name(), s.isShowStudentNumber(),
                s.isShowCourseCompletions(), s.isShowProgramPoints(),
                s.getDisplayNameMode().name(), s.fieldScopes(), s.isSmallGroupGuard());
    }
}
