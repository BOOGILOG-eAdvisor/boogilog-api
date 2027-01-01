package com.boogilog.api.hompy.home;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface HomeIntroRepository extends JpaRepository<HomeIntro, Long> {

    /** 같은 입학연도 + 이 트랙을 고른 학생 수 (소수 조합 보호용) */
    @Query("""
            select count(p) from StudentProfile p
            where p.admissionYear = :year
              and p.userId in (select t.userId from StudentTrack t where t.academicUnitId = :unitId)
            """)
    long countSameYearAndTrack(@Param("year") Integer year, @Param("unitId") String unitId);
}
