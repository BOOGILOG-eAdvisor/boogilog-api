package com.boogilog.api.roadmap.fork;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ForkChangeRepository extends JpaRepository<ForkChange, Long> {

    List<ForkChange> findByForkIdOrderByIdAsc(Long forkId);

    void deleteByForkId(Long forkId);
}
