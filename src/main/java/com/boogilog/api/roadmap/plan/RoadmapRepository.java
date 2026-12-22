package com.boogilog.api.roadmap.plan;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RoadmapRepository extends JpaRepository<Roadmap, Long> {

    List<Roadmap> findByUserIdOrderByIdAsc(Long userId);

    @Query("select r from Roadmap r where r.isPrimary = true and r.userId in :userIds")
    List<Roadmap> findPrimaryByUserIds(@Param("userIds") Collection<Long> userIds);
}
