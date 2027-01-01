package com.boogilog.api.hompy.home.dto;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * 소개글·BGM·별명 저장. 바꿀 값만 보내면 되고, ""를 보내면 지워진다.
 * bgmUrl은 http(s) 주소만 (Spotify·유튜브 링크 등)
 */
public record IntroRequest(
        @Size(max = 1000) String intro,
        @Size(max = 100) String bgmTitle,
        @Size(max = 500) @Pattern(regexp = "^$|^https?://\\S+$", message = "http:// 또는 https:// 주소만 넣을 수 있어요") String bgmUrl,
        @Size(max = 30) String nickname
) {
}
