package com.boogilog.api.roadmap.student;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StudentTrackRepository extends JpaRepository<StudentTrack, StudentTrack.Key> {

    List<StudentTrack> findByUserIdOrderByTrackSlot(Long userId);

    List<StudentTrack> findByUserIdInOrderByUserIdAscTrackSlotAsc(Collection<Long> userIds);
}
