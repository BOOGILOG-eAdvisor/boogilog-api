package com.boogilog.api.roadmap.school;

import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ExtracurricularProgramRepository extends JpaRepository<ExtracurricularProgram, String> {

    /** 비교과 검색. keyword·category 는 소문자·띄어쓰기 없는 글자("" 이면 전체). category 는 지원영역이나 활동형태 */
    @Query("""
            select p from ExtracurricularProgram p
            where (:keyword = '' or locate(:keyword, lower(replace(p.programName, ' ', ''))) > 0)
              and (:category = '' or lower(replace(p.supportArea, ' ', '')) = :category
                   or lower(replace(p.activityType, ' ', '')) = :category)
            order by p.programId
            """)
    List<ExtracurricularProgram> search(String keyword, String category, Pageable pageable);
}
