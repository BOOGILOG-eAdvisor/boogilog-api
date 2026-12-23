package com.boogilog.api.hompy.roomobject;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RoomObjectRepository extends JpaRepository<RoomObject, Long> {

    List<RoomObject> findByUserIdOrderByAcquiredAtAsc(Long userId);

    List<RoomObject> findByPost_Id(Long postId);
}
