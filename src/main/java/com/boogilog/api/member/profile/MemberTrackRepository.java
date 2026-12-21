package com.boogilog.api.member.profile;

import com.boogilog.api.roadmap.student.StudentTrack;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MemberTrackRepository extends JpaRepository<StudentTrack, StudentTrack.Key> {

    List<StudentTrack> findByUserIdOrderByTrackSlotAsc(Long userId);
}
