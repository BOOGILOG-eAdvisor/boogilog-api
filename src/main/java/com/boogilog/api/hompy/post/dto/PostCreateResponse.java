package com.boogilog.api.hompy.post.dto;

import com.boogilog.api.hompy.roomobject.dto.RoomObjectResponse;

/**
 * 게시글 등록 응답: 저장한 글 + 이번에 받은 오브젝트.
 * 오브젝트를 주지 않는 카테고리면 grantedObject는 null.
 */
public record PostCreateResponse(
        PostResponse post,
        RoomObjectResponse grantedObject
) {
}
