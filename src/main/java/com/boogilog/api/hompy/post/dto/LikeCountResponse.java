package com.boogilog.api.hompy.post.dto;

/** 게시글 좋아요 누른 뒤 결과 */
public record LikeCountResponse(long likeCount, boolean likedByMe) {
}
