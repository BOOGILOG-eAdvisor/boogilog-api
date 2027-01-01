package com.boogilog.api.hompy.post.dto;

import com.boogilog.api.hompy.post.Post;
import java.time.LocalDateTime;

public record PostResponse(
        Long id,
        Long userId,
        String category,
        String categoryLabel,
        String title,
        String content,
        boolean achieved,
        String visibility,
        String myRole,
        String resultUrl,
        String learned,
        String aiSummary,
        long likeCount,
        boolean likedByMe,
        Integer displayOrder,
        LocalDateTime createdAt
) {
    /** 방금 만든 글 (좋아요 0) */
    public static PostResponse from(Post post) {
        return of(post, 0, false);
    }

    public static PostResponse of(Post post, long likeCount, boolean likedByMe) {
        return new PostResponse(
                post.getId(),
                post.getUserId(),
                post.getCategory().name(),
                post.getCategory().getLabel(),
                post.getTitle(),
                post.getContent(),
                post.isAchieved(),
                post.getVisibility().name(),
                post.getMyRole(),
                post.getResultUrl(),
                post.getLearned(),
                post.getAiSummary(),
                likeCount,
                likedByMe,
                post.getDisplayOrder(),
                post.getCreatedAt()
        );
    }
}
