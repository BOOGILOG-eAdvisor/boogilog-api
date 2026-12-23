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

    /**
     * 고른 트랙·학과로 이수유형을 정한다. 둘이면 융합전공Ⅰ(39+39), 학과·전공 하나면 심화전공(78).
     * 트랙 하나는 아직 2트랙을 안 고른 상태라 null (트랙별 기준 없음).
     */
    public String completionType(List<String> unitIds) {
        if (unitIds.size() >= 2) {
            return RequirementKey.DOUBLE_TRACK;
        }
        boolean singleMajor = unitIds.size() == 1 && unitRepository.findById(unitIds.get(0))
                .map(u -> !u.isTrack()).orElse(false);
        return singleMajor ? RequirementKey.SINGLE_MAJOR : null;
    }

    public List<TrackCurriculum> load(List<String> unitIds) {
        return unitIds.stream().map(this::load).toList();
    }
}
