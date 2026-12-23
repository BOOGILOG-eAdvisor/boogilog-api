package com.boogilog.api.hompy.roomobject.dto;

import com.boogilog.api.hompy.post.Post;
import com.boogilog.api.hompy.roomobject.RoomObject;

/**
 * 오브젝트 응답. 연결된 글이 있으면 글 id와 제목도 같이 준다 (오브젝트 클릭 → 글 열기).
 */
public record RoomObjectResponse(
        Long id,
        String type,
        String typeLabel,
        Long postId,
        String postTitle,
        Integer x,
        Integer y
) {
    /** 주인이 볼 때 (연결된 글을 항상 보여 준다) */
    public static RoomObjectResponse from(RoomObject object) {
        return from(object, object.getUserId());
    }

    /**
     * 보는 사람 기준. 연결된 글이 비공개라 볼 수 없으면 postId·postTitle을 null로 준다.
     * 프론트는 오브젝트를 누르면 postId로 GET /posts/{postId}를 부르면 된다.
     */
    public static RoomObjectResponse from(RoomObject object, Long viewerId) {
        Post post = object.getPost();
        if (post != null && !post.isVisibleTo(viewerId)) {
            post = null;
        }
        return new RoomObjectResponse(
                object.getId(),
                object.getType().name(),
                object.getType().getLabel(),
                post == null ? null : post.getId(),
                post == null ? null : post.getTitle(),
                object.getX(),
                object.getY()
        );
    }
}
