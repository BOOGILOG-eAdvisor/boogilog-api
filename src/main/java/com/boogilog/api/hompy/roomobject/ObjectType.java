package com.boogilog.api.hompy.roomobject;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 미니룸 오브젝트 18종 (기획 문서 확정, 카테고리별 3종). 이름은 data 레포 시드와 같다.
 * 트로피·자격증 액자는 achieved(수상·합격)일 때만 나온다. 고르는 규칙은 ObjectPicker.
 */
@Getter
@RequiredArgsConstructor
public enum ObjectType {
    // 수업
    BOOK_STACK("책 더미"),
    SKETCHBOOK("스케치북"),
    PRACTICE_KIT("실습 도구함"),
    // 해커톤
    LAPTOP("노트북"),
    IDEA_BOARD("아이디어 보드"),
    PROTOTYPE_BOX("시제품 상자"),
    // 공모전
    ENTRY_BADGE("참가 명찰"),
    ENTRY_FRAME("출품작 액자"),
    TROPHY("트로피"),
    // 자격증
    WORKBOOK("문제집"),
    EXAM_TIMER("시험 타이머"),
    LICENSE_FRAME("자격증 액자"),
    // 비교과
    EVENT_POSTER("행사 포스터"),
    ACTIVITY_BADGE("활동 배지"),
    PHOTO_ALBUM("활동 사진 앨범"),
    // 프로젝트
    BLUEPRINT("설계도"),
    RESULT_STAND("결과물 전시대"),
    PROJECT_BOARD("프로젝트 보드");

    private final String label;
}
