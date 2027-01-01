package com.boogilog.api.roadmap.recommend;

import com.boogilog.api.common.ApiException;
import com.boogilog.api.roadmap.career.CareerSuggester;
import com.boogilog.api.roadmap.career.TrackCareerCatalog;
import com.boogilog.api.roadmap.completion.CourseCompletion;
import com.boogilog.api.roadmap.completion.CourseCompletionRepository;
import com.boogilog.api.roadmap.completion.CourseCompletionService;
import com.boogilog.api.roadmap.graduation.CreditAnalyzer;
import com.boogilog.api.roadmap.graduation.TrackCurriculum;
import com.boogilog.api.roadmap.recommend.TrackScorer.GradedCourse;
import com.boogilog.api.roadmap.recommend.dto.TrackRecommendationRequest;
import com.boogilog.api.roadmap.recommend.dto.TrackRecommendationResponse;
import com.boogilog.api.roadmap.recommend.dto.TrackRecommendationResponse.Combo;
import com.boogilog.api.roadmap.recommend.dto.TrackRecommendationResponse.Item;
import com.boogilog.api.roadmap.recommend.dto.TrackRecommendationResponse.Senior;
import com.boogilog.api.roadmap.recommend.dto.TrackRecommendationResponse.TrackRef;
import com.boogilog.api.roadmap.recommend.dto.TrackRecommendationResponse.TrackScore;
import com.boogilog.api.roadmap.school.AcademicUnit;
import com.boogilog.api.roadmap.school.AcademicUnitRepository;
import com.boogilog.api.roadmap.school.CurriculumCourse;
import com.boogilog.api.roadmap.school.CurriculumCourseRepository;
import com.boogilog.api.roadmap.school.DataStatus;
import com.boogilog.api.roadmap.senior.SeniorCareers;
import com.boogilog.api.roadmap.senior.SeniorService;
import com.boogilog.api.roadmap.student.StudentProfile;
import com.boogilog.api.roadmap.student.StudentProfileRepository;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 1학년 트랙 추천. 후보는 교육과정 데이터가 들어 있는 트랙과, 학과로 입학했으면 자기 학과. */
@Service
@RequiredArgsConstructor
public class TrackRecommendationService {

    private static final int SENIORS_PER_TRACK = 3;

    private final AcademicUnitRepository unitRepository;
    private final CurriculumCourseRepository curriculumRepository;
    private final CourseCompletionRepository completionRepository;
    private final CourseCompletionService completionService;
    private final SeniorService seniorService;
    private final SeniorCareers seniorCareers;
    private final StudentProfileRepository profileRepository;
    private final TrackCareerCatalog careerCatalog;

    @Transactional(readOnly = true)
    public TrackRecommendationResponse recommend(Long userId, TrackRecommendationRequest req) {
        AcademicUnit admission = admissionUnit(userId, req);
        String admissionUnitId = admission == null ? null : admission.getUnitId();
        Map<String, AcademicUnit> units = unitRepository.findAll().stream()
                .collect(Collectors.toMap(AcademicUnit::getUnitId, Function.identity()));
        // 상상력인재학부처럼 아직 학부를 안 정한 소속이면 입학 학과가 없는 것으로 본다
        boolean undecided = admission != null && "학부".equals(admission.getUnitType());
        Set<String> homeIds = admission == null || undecided ? Set.of() : units.values().stream()
                .filter(u -> isHome(u, admission)).map(AcademicUnit::getUnitId).collect(Collectors.toSet());

        List<TrackCurriculum> candidates = candidates(admissionUnitId);
        boolean homeReady = candidates.stream().anyMatch(t -> homeIds.contains(t.unitId()));
        RecommendScope scope = req.scope() == null ? RecommendScope.SCHOOL : req.scope();
        String notice = null;
        if (scope == RecommendScope.DEPARTMENT) {
            if (admission == null) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "우리 학부 안에서 추천받으려면 입학 학과를 알려 주세요");
            }
            if (undecided) {
                scope = RecommendScope.SCHOOL;
                notice = "아직 학부가 정해지지 않아서 학교 전체 트랙에서 추천했어요";
            } else {
                candidates = candidates.stream().filter(t -> homeIds.contains(t.unitId())).toList();
                notice = homeReady ? null : "우리 학부 트랙은 교육과정 자료를 준비하고 있어요. 학교 전체로 바꿔 보세요";
            }
        } else if (!homeIds.isEmpty() && !homeReady) {
            notice = "우리 학부 트랙은 교육과정 자료를 준비하고 있어서 다른 학부 트랙만 추천했어요";
        }

        List<GradedCourse> graded = gradedCourses(userId, req);
        List<Item> byGrades = TrackScorer.byGrades(graded, candidates);
        List<Item> byCareer = TrackScorer.byCareer(req.careerCategory(), req.interests(),
                req.assessment() == null ? null : req.assessment().topJobs(), candidates, TrackProfile.DEFAULTS);

        Map<String, String> departments = new HashMap<>();
        units.values().forEach(u -> departments.put(u.getUnitId(), u.getDepartmentName()));
        List<TrackScore> scores = ComboScorer.score(new ComboScorer.Input(req.careerCategory(), req.interests(),
                        req.assessment() == null ? null : req.assessment().hollandCode(),
                        seniorCareers.trackShares(userId, req.careerCategory()), passedCourses(userId, req)),
                candidates, TrackProfile.DEFAULTS, departments);
        List<Combo> combos = ComboScorer.combos(scores, homeIds, admissionUnitId);

        TrackRef bestHome = scores.stream().filter(s -> homeIds.contains(s.unitId()))
                .min(ComboScorer.better(admissionUnitId)).map(s -> new TrackRef(s.unitId(), s.name())).orElse(null);
        TrackRecommendationResponse.Combination combination =
                TrackScorer.homeFirst(TrackScorer.combine(byGrades, byCareer), homeIds, bestHome);
        return new TrackRecommendationResponse(byGrades, byCareer, combination, seniors(userId, req, combination),
                preparing(req, admissionUnitId, scope == RecommendScope.DEPARTMENT ? homeIds : units.keySet()),
                combos, scope, notice);
    }

    /** 요청에 넣은 입학 학과. 비우면 저장된 내 프로필에서 찾는다 (없으면 null) */
    private AcademicUnit admissionUnit(Long userId, TrackRecommendationRequest req) {
        if (req.admissionUnitId() != null) {
            return unitRepository.findById(req.admissionUnitId())
                    .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "입학 학과를 찾을 수 없어요"));
        }
        return userId == null ? null : profileRepository.findById(userId).map(StudentProfile::getAdmissionUnitId)
                .flatMap(unitRepository::findById).orElse(null);
    }

    /** 입학한 바로 그 학과이거나 같은 학부의 트랙 */
    private static boolean isHome(AcademicUnit unit, AcademicUnit admission) {
        return unit.getUnitId().equals(admission.getUnitId()) || (unit.isTrack() && admission.getDepartmentName() != null
                && admission.getDepartmentName().equals(unit.getDepartmentName()));
    }

    /**
     * 희망 진로·관심사와 맞지만 교육과정 자료가 아직 없는 트랙. 로드맵을 못 만드니 추천과 섞지 않고 따로 준다.
     * 학과는 고를 수 있는 트랙이 아니라서 입학한 학과일 때만 넣는다.
     */
    private List<Item> preparing(TrackRecommendationRequest req, String admissionUnitId, Set<String> inScope) {
        Set<String> supported = new HashSet<>(curriculumRepository.findUnitIdsWithCurriculum());
        Map<String, String> names = unitRepository.findAll().stream()
                .filter(u -> !supported.contains(u.getUnitId()) && inScope.contains(u.getUnitId()))
                .filter(u -> "트랙".equals(u.getUnitType()) || u.getUnitId().equals(admissionUnitId))
                .collect(Collectors.toMap(AcademicUnit::getUnitId, AcademicUnit::getDisplayName));
        List<String> keywords = new ArrayList<>();
        if (req.careerCategory() != null) {
            keywords.addAll(List.of(req.careerCategory().split("[·,/]+")));
        }
        if (req.interests() != null) {
            keywords.addAll(req.interests());
        }
        return CareerSuggester.bestPerTrack(careerCatalog.all(), names, keywords,
                        req.assessment() == null ? null : req.assessment().topJobs()).stream()
                .limit(TrackScorer.MAX_ITEMS)
                .map(s -> new Item(s.unitId(), s.unitName(), s.score(), s.reason(), DataStatus.UNSUPPORTED))
                .toList();
    }

    /** 추천한 1·2트랙에서 진로가 비슷한 선배 (트랙마다 최대 3명, 미니홈피를 공개한 선배만) */
    private List<Senior> seniors(Long userId, TrackRecommendationRequest req,
                                 TrackRecommendationResponse.Combination combination) {
        String interests = req.interests() == null ? null : String.join(",", req.interests());
        List<Senior> result = new ArrayList<>();
        Set<Long> seen = new HashSet<>();
        Stream.of(combination.track1(), combination.track2()).filter(Objects::nonNull).forEach(track ->
                seniorService.recommend(userId, Set.of(track.unitId()), req.careerCategory(), interests,
                                SENIORS_PER_TRACK).stream()
                        .filter(s -> seen.add(s.userId()))
                        .forEach(s -> result.add(new Senior(s.userId(), s.displayName(), track.unitId()))));
        return result;
    }

    /** 학과·전공(예: AI응용학과, 발레전공)은 입학할 때 정해져서 트랙처럼 고를 수 없다 → 자기 학과만 후보에 넣는다 */
    private List<TrackCurriculum> candidates(String admissionUnitId) {
        Map<String, List<CurriculumCourse>> byUnit = curriculumRepository
                .findByAcademicUnitIdIn(curriculumRepository.findUnitIdsWithCurriculum()).stream()
                .collect(Collectors.groupingBy(CurriculumCourse::getAcademicUnitId));
        List<TrackCurriculum> result = new ArrayList<>();
        unitRepository.findAllById(byUnit.keySet()).stream()
                .filter(u -> u.isTrack() || u.getUnitId().equals(admissionUnitId))
                .sorted(Comparator.comparing(AcademicUnit::getUnitId))
                .forEach(u -> result.add(
                        TrackCurriculum.of(u.getUnitId(), u.getDisplayName(), byUnit.get(u.getUnitId()))));
        return result;
    }

    /** 통과한 과목코드. 성적은 아직 몰라도 되고(온보딩에서 과목만 고른 경우), F·NP 는 뺀다 */
    private Set<String> passedCourses(Long userId, TrackRecommendationRequest req) {
        if (req.grades() != null && !req.grades().isEmpty()) {
            return req.grades().stream().filter(g -> g.courseCode() != null && passed(g.grade()))
                    .map(g -> g.courseCode().trim().toUpperCase()).collect(Collectors.toSet());
        }
        if (userId == null) {
            return Set.of();
        }
        return CreditAnalyzer.latestCompleted(
                        completionRepository.findByUserIdOrderByAcademicYearAscSemesterAscIdAsc(userId)).stream()
                .filter(c -> c.getMatchCode() != null && passed(c.getGradeValue()))
                .map(CourseCompletion::getMatchCode).collect(Collectors.toSet());
    }

    private static boolean passed(String grade) {
        return grade == null || !Set.of("F", "NP").contains(grade.trim().toUpperCase());
    }

    /** 요청에 성적을 넣었으면 그것을, 아니면 저장된 내 이수 내역(재수강은 마지막 것)을 쓴다 */
    private List<GradedCourse> gradedCourses(Long userId, TrackRecommendationRequest req) {
        Map<String, Double> credits = completionService.curriculumCredits();
        if (req.grades() != null && !req.grades().isEmpty()) {
            Map<String, String> names = curriculumRepository.findAll().stream()
                    .collect(Collectors.toMap(CurriculumCourse::getCourseCode,
                            CurriculumCourse::getReportedCourseName, (a, b) -> a));
            return req.grades().stream()
                    .filter(g -> g.courseCode() != null && g.grade() != null)
                    .map(g -> {
                        String code = g.courseCode().trim().toUpperCase();
                        return new GradedCourse(code, names.getOrDefault(code, code), g.grade().trim().toUpperCase(),
                                credits.getOrDefault(code, CourseCompletionService.DEFAULT_CREDITS));
                    })
                    .toList();
        }
        if (userId == null) {
            return List.of();
        }
        List<CourseCompletion> latest = CreditAnalyzer.latestCompleted(
                completionRepository.findByUserIdOrderByAcademicYearAscSemesterAscIdAsc(userId));
        return latest.stream()
                .map(c -> new GradedCourse(c.getMatchCode(), c.getCourseNameSnapshot(), c.getGradeValue(),
                        CourseCompletionService.creditsOf(c, credits)))
                .toList();
    }
}
