package com.boogilog.api.member.profile.dto;

import com.boogilog.api.roadmap.student.StudentProfile;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

public record ProfileResponse(
        Long userId,
        String studentNumber,
        Integer admissionYear,
        Integer currentGrade,
        String admissionUnitId,
        String admissionType,
        String desiredCareer,
        List<String> interests,
        String bio,
        String avatarKey,
        LocalDateTime updatedAt
) {
    /** interests는 DB에 "게임,그림,코딩"처럼 쉼표로 이어서 저장한다 */
    public static final String SEPARATOR = ",";

    public static ProfileResponse from(StudentProfile p) {
        List<String> interests = (p.getInterests() == null || p.getInterests().isBlank())
                ? List.of()
                : Arrays.stream(p.getInterests().split(SEPARATOR)).map(String::trim).toList();
        return new ProfileResponse(
                p.getUserId(), p.getStudentNumber(), p.getAdmissionYear(), p.getCurrentGrade(),
                p.getAdmissionUnitId(), p.getAdmissionType(), p.getDesiredCareer(),
                interests, p.getBio(), p.getAvatarKey(), p.getUpdatedAt());
    }
}
