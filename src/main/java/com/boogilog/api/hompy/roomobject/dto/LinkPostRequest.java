package com.boogilog.api.hompy.roomobject.dto;

import jakarta.validation.constraints.NotNull;

/** 오브젝트에 연결할 게시글 id */
public record LinkPostRequest(
        @NotNull Long postId
) {
}
