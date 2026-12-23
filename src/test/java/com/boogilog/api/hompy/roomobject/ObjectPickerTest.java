package com.boogilog.api.hompy.roomobject;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.boogilog.api.hompy.post.Category;
import com.boogilog.api.hompy.post.PostKind;
import java.util.EnumSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ObjectPickerTest {

    private final ObjectPicker picker = new ObjectPicker();

    @Test
    void 수상_합격이면_트로피_자격증액자() {
        assertEquals(ObjectType.TROPHY, picker.pick(Category.CONTEST, true, null));
        assertEquals(ObjectType.LICENSE_FRAME, picker.pick(Category.CERTIFICATE, true, PostKind.CERT_WRITTEN));
    }

    @Test
    void 수상_안했으면_트로피는_안나온다() {
        for (int i = 0; i < 50; i++) {
            assertNotEquals(ObjectType.TROPHY, picker.pick(Category.CONTEST, false, null));
            assertNotEquals(ObjectType.LICENSE_FRAME, picker.pick(Category.CERTIFICATE, false, null));
        }
        assertEquals(ObjectType.ENTRY_BADGE, picker.pick(Category.CONTEST, false, null));
        assertEquals(ObjectType.WORKBOOK, picker.pick(Category.CERTIFICATE, false, null));
    }

    @Test
    void 세부구분을_고르면_그_오브젝트() {
        for (PostKind kind : PostKind.values()) {
            assertEquals(kind.getObjectType(), picker.pick(kind.getCategory(), false, kind));
        }
    }

    @Test
    void 랜덤은_그_카테고리_안에서만() {
        Set<ObjectType> classPool = EnumSet.of(ObjectType.BOOK_STACK, ObjectType.SKETCHBOOK, ObjectType.PRACTICE_KIT);
        for (int i = 0; i < 50; i++) {
            assertTrue(classPool.contains(picker.pick(Category.CLASS, false, null)));
        }
    }

    @Test
    void 오브젝트_18종을_모두_받을_수_있다() {
        Set<ObjectType> reachable = EnumSet.of(ObjectType.TROPHY, ObjectType.LICENSE_FRAME);
        for (PostKind kind : PostKind.values()) {
            reachable.add(kind.getObjectType());
        }
        assertEquals(EnumSet.allOf(ObjectType.class), reachable);
        assertEquals(18, ObjectType.values().length);
    }
}
