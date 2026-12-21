package com.boogilog.api.roadmap.school;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AcademicUnitRepository extends JpaRepository<AcademicUnit, String> {

    List<AcademicUnit> findByCollegeNameOrderByUnitId(String collegeName);
}
