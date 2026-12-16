package com.boogilog.api.hompy.roomobject.dto;

import com.boogilog.api.hompy.post.Post;
import com.boogilog.api.hompy.roomobject.RoomObject;

/**
 * 오브젝트 응답. 연결된 글이 있으면 글 id와 제목도 같이 준다.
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
    public static RoomObjectResponse from(RoomObject object) {
        Post post = object.getPost();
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
