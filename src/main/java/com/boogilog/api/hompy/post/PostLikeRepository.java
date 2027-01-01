package com.boogilog.api.hompy.post;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PostLikeRepository extends JpaRepository<PostLike, PostLike.Key> {

    long countByPostId(Long postId);

    List<PostLike> findByPostId(Long postId);

    List<PostLike> findByUserIdAndPostIdIn(Long userId, Collection<Long> postIds);

    /** [postId, 좋아요 수] 묶음 */
    @Query("select l.postId, count(l) from PostLike l where l.postId in :postIds group by l.postId")
    List<Object[]> countGroupByPostId(@Param("postIds") Collection<Long> postIds);
}
