package com.boogilog.api.hompy.minihome;

import java.time.LocalDateTime;
import org.springframework.data.jpa.repository.JpaRepository;

public interface HomepageVisitRepository extends JpaRepository<HomepageVisit, Long> {

    long countByOwnerUserId(Long ownerUserId);

    long countByOwnerUserIdAndVisitedAtGreaterThanEqual(Long ownerUserId, LocalDateTime from);

    boolean existsByOwnerUserIdAndVisitorUserIdAndVisitedAtGreaterThanEqual(
            Long ownerUserId, Long visitorUserId, LocalDateTime from);
}
