package com.boogilog.api.roadmap.school;

import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface CourseCatalogRepository extends JpaRepository<CourseCatalog, String> {

    /**
     * 과목 검색. keyword 는 소문자·띄어쓰기 없는 글자("" 이면 전체), year·semester 는 null 이면 안 거른다.
     * 과목 마스터에 이름이 비어 있는 과목(이름 확인 전)은 교육과정에 적힌 이름으로 찾고, 어디에도 이름이 없으면 뺀다.
     * 이름이 keyword 로 시작하는 과목이 먼저 온다.
     */
    @Query("""
            select c from CourseCatalog c
            where (c.courseName is not null or exists (select 1 from CurriculumCourse n
                      where coalesce(n.catalogCourseCode, n.reportedCourseCode) = c.courseCode))
              and (:keyword = ''
                   or locate(:keyword, lower(c.courseCode)) > 0
                   or locate(:keyword, lower(replace(c.courseName, ' ', ''))) > 0
                   or exists (select 1 from CurriculumCourse m
                      where coalesce(m.catalogCourseCode, m.reportedCourseCode) = c.courseCode
                        and locate(:keyword, lower(replace(m.reportedCourseName, ' ', ''))) > 0))
              and (:semester is null or exists (select 1 from CourseOffering o
                      where o.courseCode = c.courseCode and o.academicYear = :year and o.semester = :semester))
            order by case when locate(:keyword, lower(replace(c.courseName, ' ', ''))) = 1 then 0 else 1 end,
                     c.courseName, c.courseCode
            """)
    List<CourseCatalog> search(String keyword, Integer year, Integer semester, Pageable pageable);
}
