package com.boogilog.api.hompy.post;

import com.boogilog.api.hompy.roomobject.ObjectType;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 글의 세부 구분 (기획 문서의 '지급 기준'). 고르면 받는 오브젝트가 정해진다. 선택 입력.
 * 수상(트로피)·합격(자격증 액자)은 여기 없고 achieved=true로만 받는다.
 */
@Getter
@RequiredArgsConstructor
public enum PostKind {
    CLASS_THEORY(Category.CLASS, "이론 수업", ObjectType.BOOK_STACK),
    CLASS_CREATIVE(Category.CLASS, "디자인·창작 수업", ObjectType.SKETCHBOOK),
    CLASS_PRACTICE(Category.CLASS, "실험·실습 수업", ObjectType.PRACTICE_KIT),

    HACKATHON_DEV(Category.HACKATHON, "개발", ObjectType.LAPTOP),
    HACKATHON_PLANNING(Category.HACKATHON, "기획·문제 해결", ObjectType.IDEA_BOARD),
    HACKATHON_PRODUCT(Category.HACKATHON, "제품·창업", ObjectType.PROTOTYPE_BOX),

    CONTEST_JOIN(Category.CONTEST, "참가", ObjectType.ENTRY_BADGE),
    CONTEST_ENTRY(Category.CONTEST, "작품 출품", ObjectType.ENTRY_FRAME),

    CERT_WRITTEN(Category.CERTIFICATE, "필기 준비", ObjectType.WORKBOOK),
    CERT_PRACTICAL(Category.CERTIFICATE, "실기 준비", ObjectType.EXAM_TIMER),

    EXTRA_EVENT(Category.EXTRACURRICULAR, "특강·행사", ObjectType.EVENT_POSTER),
    EXTRA_MENTORING(Category.EXTRACURRICULAR, "멘토링·봉사", ObjectType.ACTIVITY_BADGE),
    EXTRA_EXPERIENCE(Category.EXTRACURRICULAR, "체험·탐방", ObjectType.PHOTO_ALBUM),

    PROJECT_DESIGN(Category.PROJECT, "설계·디자인", ObjectType.BLUEPRINT),
    PROJECT_RESULT(Category.PROJECT, "만든 결과물", ObjectType.RESULT_STAND),
    PROJECT_PLANNING(Category.PROJECT, "기획·분석", ObjectType.PROJECT_BOARD);

    private final Category category;
    private final String label;
    private final ObjectType objectType;
}
