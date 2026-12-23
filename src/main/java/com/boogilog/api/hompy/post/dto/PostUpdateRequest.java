package com.boogilog.api.hompy.post.dto;

import com.boogilog.api.hompy.post.PostVisibility;
import jakarta.validation.constraints.Size;

/**
 * 게시글 수정 요청. 바꿀 값만 보내면 된다 (안 보낸 값은 그대로).
 * 선택 칸(myRole, resultUrl, learned)은 ""를 보내면 지워진다.
 * 카테고리·수상 여부는 이미 받은 오브젝트와 묶여 있어서 바꾸지 않는다.
 */
public record PostUpdateRequest(
        @Size(min = 1, max = 100) String title,
        @Size(min = 1) String content,
        PostVisibility visibility,
        @Size(max = 100) String myRole,
        @Size(max = 500) String resultUrl,
        String learned
) {
}
