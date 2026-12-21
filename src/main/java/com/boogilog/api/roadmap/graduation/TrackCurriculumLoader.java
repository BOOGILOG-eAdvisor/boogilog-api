package com.boogilog.api.roadmap.graduation;

import com.boogilog.api.roadmap.school.AcademicUnit;
import com.boogilog.api.roadmap.school.AcademicUnitRepository;
import com.boogilog.api.roadmap.school.CurriculumCourseRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** 트랙 id 로 이름과 교육과정을 묶어서 불러온다 */
@Component
@RequiredArgsConstructor
public class TrackCurriculumLoader {

    private final AcademicUnitRepository unitRepository;
    private final CurriculumCourseRepository curriculumRepository;

    public TrackCurriculum load(String unitId) {
        String name = unitRepository.findById(unitId).map(AcademicUnit::getDisplayName).orElse(unitId);
        return TrackCurriculum.of(unitId, name, curriculumRepository
                .findByAcademicUnitIdOrderByRecommendedYearAscRecommendedSemesterAscSourceRowAsc(unitId));
    }

    public List<TrackCurriculum> load(List<String> unitIds) {
        return unitIds.stream().map(this::load).toList();
    }
}
