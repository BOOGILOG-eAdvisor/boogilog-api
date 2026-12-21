package com.boogilog.api.member.privacy;

/**
 * 공개 범위 3단계 (API 명세 v0.1, ERD user_privacy_settings.visibility).
 */
public enum Visibility {
    PRIVATE,   // 나만 보기 (기본값)
    HOMEPAGE,  // 미니홈피만 공개
    FORK       // 미니홈피 공개 + 로드맵 Fork 허용
}
