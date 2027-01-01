package com.boogilog.api.hompy.minihome.dto;

import com.boogilog.api.hompy.goal.dto.GoalResponse;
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
        List<GoalResponse> goals,
        List<Object> badges
) {
    /**
     * displayName: 보는 사람에게 보일 이름 (공개 설정의 실명·별명·익명). 주인에게는 실명
     * studentNumber(학번 전체)는 주인에게만. classOf("25학번" 또는 소수 조합 보호 시 "20학번대")는 '학번' 항목이 허락할 때만
     * track1·track2·desiredCareer·interests는 '트랙·진로' 항목이 허락할 때만. 성적은 넣지 않는다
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
            String avatarKey,
            String intro,
            String bgmTitle,
            String bgmUrl
    ) {
    }

    public record Visits(long today, long total) {
    }
}
