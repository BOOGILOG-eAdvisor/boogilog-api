package com.boogilog.api.roadmap.senior;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SeniorLikeRepository extends JpaRepository<SeniorLike, SeniorLike.Key> {

    @Query("select x.ownerUserId as userId, count(x) as total from SeniorLike x "
            + "where x.ownerUserId in :userIds group by x.ownerUserId")
    List<OwnerCount> countByOwners(@Param("userIds") Collection<Long> userIds);
}
