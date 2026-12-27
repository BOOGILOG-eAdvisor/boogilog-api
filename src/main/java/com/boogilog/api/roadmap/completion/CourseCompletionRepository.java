package com.boogilog.api.roadmap.completion;

import java.util.Collection;
import java.util.List;
import java.util.Set;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface CourseCompletionRepository extends JpaRepository<CourseCompletion, Long> {

    List<CourseCompletion> findByUserIdOrderByAcademicYearAscSemesterAscIdAsc(Long userId);

    List<CourseCompletion> findByUserIdAndReportedCourseCode(Long userId, String reportedCourseCode);

    List<CourseCompletion> findByUserIdInAndCompletionStatus(Collection<Long> userIds, CompletionStatus status);

    /** 교양으로 들은 기록이 있는 과목코드. 과목 마스터에 이수구분이 없어서 이수 기록으로 교양인지 알아낸다 */
    @Query("select distinct coalesce(c.courseCode, c.reportedCourseCode) from CourseCompletion c "
            + "where c.completionCategory like '교%'")
    Set<String> findGeneralCourseCodes();
}
