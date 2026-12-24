package com.boogilog.api.roadmap.school;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface CurriculumCourseRepository extends JpaRepository<CurriculumCourse, Integer> {

    List<CurriculumCourse> findByAcademicUnitIdOrderByRecommendedYearAscRecommendedSemesterAscSourceRowAsc(String unitId);

    List<CurriculumCourse> findByAcademicUnitIdIn(Collection<String> unitIds);

    @Query("select c from CurriculumCourse c "
            + "where coalesce(c.catalogCourseCode, c.reportedCourseCode) in :courseCodes order by c.sourceRow")
    List<CurriculumCourse> findByCourseCodes(Collection<String> courseCodes);

    /** 교육과정 데이터가 들어 있는 트랙 id 목록 = 지금 추천할 수 있는 트랙 */
    @Query("select distinct c.academicUnitId from CurriculumCourse c where c.academicUnitId is not null")
    List<String> findUnitIdsWithCurriculum();
}
