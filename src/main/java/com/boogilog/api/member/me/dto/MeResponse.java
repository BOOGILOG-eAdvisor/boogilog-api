package com.boogilog.api.member.me.dto;

/**
 * GET /me: 화면 위쪽에 늘 보이는 내 기본 정보.
 * displayName은 users 테이블에 계정이 있어야 나온다 (회원가입 전 시연 학생은 null일 수 있음).
 */
public record MeResponse(
        Long userId,
        String displayName,
        Integer currentGrade,
        String track1,
        String track2,
        String avatarKey,
        String visibility,
        boolean profileCompleted
) {
}
