package com.boogilog.api.hompy.post.dto;

import com.boogilog.api.hompy.roomobject.dto.RoomObjectResponse;

/**
 * 게시글 등록 응답: 저장한 글 + 이번에 받은 오브젝트.
 * 6개 카테고리 모두 오브젝트를 하나 준다.
 */
public record PostCreateResponse(
        PostResponse post,
        RoomObjectResponse grantedObject
) {
}
