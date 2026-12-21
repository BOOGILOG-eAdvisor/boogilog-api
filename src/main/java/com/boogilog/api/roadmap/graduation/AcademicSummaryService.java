package com.boogilog.api.roadmap.graduation;

import static com.boogilog.api.roadmap.graduation.RequirementKey.*;

import com.boogilog.api.common.ApiException;
import com.boogilog.api.roadmap.completion.CourseCompletionRepository;
import com.boogilog.api.roadmap.completion.CourseCompletionService;
import com.boogilog.api.roadmap.completion.GradePoint;
import com.boogilog.api.roadmap.completion.ProgramCompletionRepository;
import com.boogilog.api.roadmap.graduation.dto.AcademicSummaryResponse;
import com.boogilog.api.roadmap.graduation.dto.AcademicSummaryResponse.CreditCategory;
import com.boogilog.api.roadmap.school.AcademicUnit;
import com.boogilog.api.roadmap.school.AcademicUnitRepository;
import com.boogilog.api.roadmap.school.CurriculumCourseRepository;
import com.boogilog.api.roadmap.school.GraduationRequirement;
import com.boogilog.api.roadmap.school.GraduationRequirementRepository;
import com.boogilog.api.roadmap.student.StudentProfile;
import com.boogilog.api.roadmap.student.StudentProfileRepository;
import com.boogilog.api.roadmap.student.StudentTrack;
import com.boogilog.api.roadmap.student.StudentTrackRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 학업 현황: 취득·필요 학점, 트랙별 남은 학점, 전필 미이수, 비교과 포인트 */
@Service
@RequiredArgsConstructor
public class AcademicSummaryService {

    private final StudentProfileRepository profileRepository;
    private final StudentTrackRepository trackRepository;
    private final AcademicUnitRepository unitRepository;
    private final CurriculumCourseRepository curriculumRepository;
    private final GraduationRequirementRepository requirementRepository;
    private final CourseCompletionRepository completionRepository;
    private final ProgramCompletionRepository programRepository;
    private final CourseCompletionService completionService;
    private final Clock clock;

    @Transactional(readOnly = true)
    public AcademicSummaryResponse summarize(Long userId) {
        StudentProfile profile = profileRepository.findById(userId)
                .orElseThrow(() -> ApiException.notFound("학적 정보를 찾을 수 없어요. 프로필을 먼저 입력해 주세요"));
        List<StudentTrack> myTracks = trackRepository.findByUserIdOrderByTrackSlot(userId);
        List<String> notes = new ArrayList<>();

        List<TrackCurriculum> tracks = new ArrayList<>();
        for (StudentTrack st : myTracks) {
            String unitId = st.getAcademicUnitId();
            String name = unitRepository.findById(unitId).map(AcademicUnit::getDisplayName).orElse(unitId);
            var courses = curriculumRepository
                    .findByAcademicUnitIdOrderByRecommendedYearAscRecommendedSemesterAscSourceRowAsc(unitId);
            if (courses.isEmpty()) {
                notes.add(name + " 교육과정 데이터가 아직 없어 이 트랙 과목은 '미분류 전공'으로 셌어요");
            }
            tracks.add(TrackCurriculum.of(unitId, name, courses));
        }
        if (tracks.isEmpty()) {
            notes.add("1·2트랙을 아직 고르지 않아 전공 학점을 트랙별로 나누지 못했어요");
        }

        String completionType = tracks.size() >= 2 ? DOUBLE_TRACK : null;
        List<GraduationRequirement> all = requirementRepository.findAll();
        GraduationRuleSet rules = GraduationRuleSet.from(all, profile.getAdmissionYear(),
                profile.getAdmissionUnitId(), completionType);
        long pending = all.stream()
                .filter(r -> !GraduationRequirement.VERIFIED.equals(r.getVerificationStatus())).count();
        if (pending > 0) {
            notes.add("확인 전(PENDING) 졸업요건 " + pending + "개는 계산에서 뺐어요");
        }

        CreditAnalyzer.Result r = CreditAnalyzer.analyze(
                completionRepository.findByUserIdOrderByAcademicYearAscSemesterAscIdAsc(userId), tracks, rules,
                completionService.curriculumCredits());

        Term current = Term.of(LocalDate.now(clock));
        ExtracurricularCalculator.Result points = ExtracurricularCalculator.calculate(
                programRepository.findByUserId(userId), current, rules.get(EXTRA_POINTS_PER_SEMESTER));

        List<CreditCategory> categories = new ArrayList<>();
        Double generalRequired = rules.get(GENERAL_CREDITS);
        categories.add(new CreditCategory("교양", null, r.generalCredits(), generalRequired,
                remaining(generalRequired, r.generalCredits()), List.of()));
        r.tracks().forEach(t -> categories.add(
                new CreditCategory(t.name(), t.unitId(), t.earned(), t.required(), t.remaining(), t.details())));

        Double totalRequired = rules.get(TOTAL_CREDITS);
        Double majorRequired = rules.get(MAJOR_CREDITS);
        return new AcademicSummaryResponse(
                tracks.size() > 0 ? tracks.get(0).name() : null,
                tracks.size() > 1 ? tracks.get(1).name() : null,
                totalRequired, r.earnedCredits(), remaining(totalRequired, r.earnedCredits()), r.inProgressCredits(),
                r.gpa(), r.majorGpa(), GradePoint.MAX,
                new CreditCategory("전공", null, r.majorCredits(), majorRequired,
                        remaining(majorRequired, r.majorCredits()), List.of()),
                categories, r.unassignedCredits(), r.missingRequiredCourses(),
                points.earnedTotal(), points.recognizedThisSemester(), points.carryOver(), points.recognizedTotal(),
                rules.get(EXTRA_POINTS), notes);
    }

    private static Double remaining(Double required, double earned) {
        return required == null ? null : CreditAnalyzer.round(Math.max(0, required - earned));
    }
}
