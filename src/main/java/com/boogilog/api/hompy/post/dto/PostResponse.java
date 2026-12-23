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
        LocalDateTime createdAt
) {
    public static PostResponse from(Post post) {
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
                post.getCreatedAt()
        );
    }
}
