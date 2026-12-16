package com.boogilog.api.hompy.roomobject;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.boogilog.api.hompy.post.Category;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ObjectPickerTest {

    private final ObjectPicker picker = new ObjectPicker();

    @Test
    void 카테고리_후보_안에서만_고른다() {
        for (Category category : Category.values()) {
            for (int i = 0; i < 50; i++) {
                Optional<ObjectType> picked = picker.pick(category);
                if (category.getObjectPool().isEmpty()) {
                    assertTrue(picked.isEmpty(), category + "는 오브젝트를 주지 않아야 해요");
                } else {
                    assertTrue(picked.isPresent() && category.getObjectPool().contains(picked.get()),
                            category + " 후보 밖의 오브젝트가 나왔어요: " + picked);
                }
            }
        }
    }
}
