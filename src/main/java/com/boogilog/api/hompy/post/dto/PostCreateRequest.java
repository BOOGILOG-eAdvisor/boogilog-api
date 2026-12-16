package com.boogilog.api.hompy.post.dto;

import com.boogilog.api.hompy.post.Category;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 게시글 등록 요청.
 * category 값 예: CLASS, HACKATHON, CONTEST, CERTIFICATE, EXTRACURRICULAR, PROJECT
 */
public record PostCreateRequest(
        @NotNull Category category,
        @NotBlank @Size(max = 100) String title,
        @NotBlank String content
) {
}
