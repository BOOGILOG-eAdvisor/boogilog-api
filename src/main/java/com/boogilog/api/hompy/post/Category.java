package com.boogilog.api.hompy.post;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 게시글 카테고리 6개 (12/22 확정). 세부 구분은 PostKind.
 */
@Getter
@RequiredArgsConstructor
public enum Category {
    CLASS("수업"),
    HACKATHON("해커톤"),
    CONTEST("공모전"),
    CERTIFICATE("자격증"),
    EXTRACURRICULAR("비교과"),
    PROJECT("프로젝트");

    private final String label;
}
