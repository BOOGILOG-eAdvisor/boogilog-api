package com.boogilog.api.roadmap.school;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CourseOfferingRepository extends JpaRepository<CourseOffering, CourseOffering.Key> {

    List<CourseOffering> findByCourseCodeInOrderByAcademicYearAscSemesterAsc(Collection<String> courseCodes);
}
