package com.boogilog.api.member.auth.dto;

/** 로그인·회원가입 응답. 프론트는 token을 저장해 두고 요청마다 Authorization: Bearer {token}으로 보낸다 */
public record AuthResponse(
        String token,
        Long userId,
        String displayName
) {
}
