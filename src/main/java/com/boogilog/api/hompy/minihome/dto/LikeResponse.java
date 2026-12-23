package com.boogilog.api.hompy.minihome.dto;

/** 좋아요 누른 뒤 결과: 지금 좋아요 수, 내가 눌렀는지 */
public record LikeResponse(long count, boolean likedByMe) {
}
