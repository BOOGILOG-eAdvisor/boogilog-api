package com.boogilog.api.member.profile;

import com.boogilog.api.roadmap.student.StudentProfile;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * 프로필 저장용. 예린 쪽에 같은 테이블을 읽는 리포지토리가 있어도,
 * 이름이 겹치면 서버가 안 뜨니까 Member로 시작하는 이름을 쓴다.
 */
public interface MemberProfileRepository extends JpaRepository<StudentProfile, Long> {

    /** 학번은 겹치면 안 된다 (ERD unique). 나 말고 같은 학번이 있는지 */
    boolean existsByStudentNumberAndUserIdNot(String studentNumber, Long userId);
}
