package com.boogilog.api.roadmap.completion;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProgramCompletionRepository extends JpaRepository<ProgramCompletion, Long> {

    List<ProgramCompletion> findByUserId(Long userId);

    List<ProgramCompletion> findByUserIdOrderByAcademicYearAscSemesterAscIdAsc(Long userId);

    List<ProgramCompletion> findByUserIdAndAcademicYearAndSemester(Long userId, Integer academicYear,
                                                                   Integer semester);
}
