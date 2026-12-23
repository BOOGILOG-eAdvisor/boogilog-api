package com.boogilog.api.hompy.post;

import com.boogilog.api.hompy.roomobject.ObjectType;
import java.util.List;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 게시글 카테고리와, 그 카테고리 글을 쓰면 받을 수 있는 오브젝트 후보.
 * 후보가 비어 있는 카테고리는 아직 팀에서 정하지 않은 것이라 오브젝트를 주지 않는다.
 */
@Getter
@RequiredArgsConstructor
public enum Category {
    CLASS("수업", List.of(ObjectType.REPORT, ObjectType.PENCIL_CASE, ObjectType.TABLET)),
    HACKATHON("해커톤", List.of(ObjectType.LAPTOP, ObjectType.COMPUTER, ObjectType.BOARD)),
    CONTEST("공모전", List.of(ObjectType.TROPHY, ObjectType.FRAME)),
    CERTIFICATE("자격증", List.of()),      // TODO 팀에서 오브젝트 정하기
    EXTRACURRICULAR("비교과", List.of()),  // TODO 팀에서 오브젝트 정하기
    PROJECT("프로젝트", List.of());        // TODO 팀에서 오브젝트 정하기

    private final String label;
    private final List<ObjectType> objectPool;
}
