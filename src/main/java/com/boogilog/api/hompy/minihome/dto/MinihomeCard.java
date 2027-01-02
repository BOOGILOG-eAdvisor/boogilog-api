package com.boogilog.api.hompy.minihome.dto;

import java.time.LocalDateTime;
import java.util.List;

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
        LocalDateTime lastPostAt,
        /** 트랙 이름 (예: 웹공학트랙). 트랙을 볼 수 없으면 null */
        String track1Name,
        String track2Name,
        /** "23학번" (학번 비공개면 null) */
        String classOf,
        /** 희망 진로 (트랙을 볼 수 없으면 null) */
        String desiredCareer,
        /** 방에 놓인 물건 종류 (획득 순) */
        List<String> objectTypes
) {
}
