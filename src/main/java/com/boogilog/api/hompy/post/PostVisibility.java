package com.boogilog.api.hompy.post;

/** 게시글 공개 범위. PRIVATE 글은 글쓴이만 볼 수 있다 (다른 사람에게는 404). */
public enum PostVisibility {
    PUBLIC,
    PRIVATE
}
