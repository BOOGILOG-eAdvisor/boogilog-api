package com.boogilog.api.member.profile.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * 1·2트랙 선택. track2는 아직 안 정했으면 null로 보낸다.
 * 예: { "track1": "T038", "track2": "T039" }
 */
public record TrackRequest(
        @NotBlank String track1,
        String track2
) {
}
