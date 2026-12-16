package com.boogilog.api.hompy.roomobject;

import com.boogilog.api.hompy.post.Category;
import com.boogilog.api.hompy.post.Post;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;
import org.springframework.stereotype.Component;

/**
 * 게시글을 보고 줄 오브젝트를 하나 고른다.
 * 지금은 카테고리 후보 중 랜덤. 3주차에 AI가 글을 분석해서 고르게 되면 이 클래스만 바꾸면 된다.
 */
@Component
public class ObjectPicker {

    /** 줄 오브젝트가 없으면(후보가 비어 있는 카테고리) Optional.empty() */
    public Optional<ObjectType> pick(Post post) {
        return pick(post.getCategory());
    }

    public Optional<ObjectType> pick(Category category) {
        List<ObjectType> pool = category.getObjectPool();
        if (pool.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(pool.get(ThreadLocalRandom.current().nextInt(pool.size())));
    }
}
