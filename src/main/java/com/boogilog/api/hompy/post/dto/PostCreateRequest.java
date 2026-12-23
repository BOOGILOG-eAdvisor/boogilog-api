package com.boogilog.api.hompy.post.dto;

import com.boogilog.api.hompy.post.Category;
import com.boogilog.api.hompy.post.PostKind;
import com.boogilog.api.hompy.post.PostVisibility;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 게시글 등록 요청. 필수는 category, title, content.
 * - category: CLASS, HACKATHON, CONTEST, CERTIFICATE, EXTRACURRICULAR, PROJECT
 * - achieved: 수상(공모전)·합격(자격증) 체크. 없으면 false
 * - kind: 세부 구분 (선택, PostKind). category에 속한 값이어야 함
 * - visibility: PUBLIC(기본) / PRIVATE
 * - myRole, resultUrl, learned: 선택 입력 칸
 */
public record PostCreateRequest(
        @NotNull Category category,
        @NotBlank @Size(max = 100) String title,
        @NotBlank String content,
        Boolean achieved,
        PostKind kind,
        PostVisibility visibility,
        @Size(max = 100) String myRole,
        @Size(max = 500) String resultUrl,
        String learned
) {
}
