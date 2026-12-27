package com.boogilog.api.member.profile.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * 프로필 저장 요청 (PUT이라 전체를 보냄). 학번·입학연도·학년·입학 학과·희망 진로는 필수.
 * 희망 진로는 명세 v0.2(12/22)에서 필수로 바뀜.
 * admissionUnitId 예: T045 (입학 학과·트랙 ID)
 * avatarKey: 캐릭터 기본형. MALE 또는 FEMALE
 */
public record ProfileRequest(
        @NotBlank @Size(max = 30) String studentNumber,
        @NotNull @Min(2015) @Max(2030) Integer admissionYear,
        @NotNull @Min(1) @Max(6) Integer currentGrade,
        @NotBlank String admissionUnitId,
        @Size(max = 30) String admissionType,
        @NotBlank @Size(max = 50) String desiredCareer,
        @Size(max = 10) List<@NotBlank @Size(max = 20) String> interests,
        @Size(max = 300) String bio,
        String avatarKey
) {
}
