package com.boogilog.api.hompy.minihome.dto;

import com.boogilog.api.hompy.post.dto.PostResponse;
import com.boogilog.api.hompy.roomobject.dto.RoomObjectResponse;
import java.util.List;

/**
 * GET /users/{userId}/minihome: 미니홈피 한 화면에 필요한 걸 한 번에.
 */
public record MinihomeResponse(
        Owner owner,
        String visibility,
        boolean isOwner,
        boolean canFork,
        Visits visits,
        LikeResponse likes,
        List<PostResponse> pinnedPosts,
        List<PostResponse> recentPosts,
        List<RoomObjectResponse> objects,
        List<Object> badges
) {
    /**
     * studentNumber(학번 전체)는 주인에게만 나온다.
     * classOf("23학번")는 주인이거나 학번 공개를 켰을 때만. 성적은 넣지 않는다.
     */
    public record Owner(
            Long userId,
            String displayName,
            String studentNumber,
            String classOf,
            Integer currentGrade,
            String admissionUnitId,
            String track1,
            String track2,
            String desiredCareer,
            List<String> interests,
            String bio,
            String avatarKey
    ) {
    }

    public record Visits(long today, long total) {
    }
}
