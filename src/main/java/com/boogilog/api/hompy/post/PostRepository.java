package com.boogilog.api.hompy.post;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PostRepository extends JpaRepository<Post, Long> {

    List<Post> findByUserIdOrderByCreatedAtDesc(Long userId);

    List<Post> findByUserIdAndCategoryOrderByCreatedAtDesc(Long userId, Category category);

    long countByUserId(Long userId);
}
