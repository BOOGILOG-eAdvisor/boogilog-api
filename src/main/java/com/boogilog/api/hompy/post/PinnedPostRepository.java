package com.boogilog.api.hompy.post;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PinnedPostRepository extends JpaRepository<PinnedPost, PinnedPost.Key> {

    List<PinnedPost> findByUserIdOrderBySlotAsc(Long userId);

    List<PinnedPost> findByPostId(Long postId);
}
