package com.boogilog.api.hompy.roomobject;

import com.boogilog.api.hompy.post.Category;
import com.boogilog.api.hompy.post.PostKind;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import org.springframework.stereotype.Component;

/**
 * 글을 쓰면 줄 오브젝트를 고른다. 규칙 (12/24 피드백):
 * 1. 공모전·자격증에서 achieved=true(수상·합격) → 트로피 / 자격증 액자
 * 2. kind(세부 구분)를 골랐으면 → 그 오브젝트
 * 3. 안 골랐으면 → 공모전은 참가 명찰, 자격증은 문제집, 나머지는 그 카테고리 3종 중 랜덤
 * 수상·합격 여부는 사용자가 체크한 값만 쓰고 AI가 추측하지 않는다.
 */
@Component
public class ObjectPicker {

    public ObjectType pick(Category category, boolean achieved, PostKind kind) {
        if (achieved && category == Category.CONTEST) {
            return ObjectType.TROPHY;
        }
        if (achieved && category == Category.CERTIFICATE) {
            return ObjectType.LICENSE_FRAME;
        }
        if (kind != null) {
            return kind.getObjectType();
        }
        if (category == Category.CONTEST) {
            return ObjectType.ENTRY_BADGE;
        }
        if (category == Category.CERTIFICATE) {
            return ObjectType.WORKBOOK;
        }
        List<PostKind> kinds = Arrays.stream(PostKind.values()).filter(k -> k.getCategory() == category).toList();
        return kinds.get(ThreadLocalRandom.current().nextInt(kinds.size())).getObjectType();
    }
}
