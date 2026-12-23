package com.boogilog.api.hompy.minihome.dto;

import java.time.LocalDateTime;

/**
 * GET /minihomes 탐색 목록의 카드 한 장.
 */
public record MinihomeCard(
        Long userId,
        String displayName,
        Integer currentGrade,
        String track1,
        String track2,
        String bio,
        String avatarKey,
        boolean canFork,
        long likeCount,
        long totalVisits,
        long postCount,
        LocalDateTime lastPostAt
) {
}
