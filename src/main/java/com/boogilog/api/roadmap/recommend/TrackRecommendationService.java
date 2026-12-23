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
import com.boogilog.api.roadmap.recommend.dto.TrackRecommendationResponse.Item;
import com.boogilog.api.roadmap.recommend.dto.TrackRecommendationResponse.Senior;
import com.boogilog.api.roadmap.school.AcademicUnit;
import com.boogilog.api.roadmap.school.AcademicUnitRepository;
import com.boogilog.api.roadmap.school.CurriculumCourse;
import com.boogilog.api.roadmap.school.CurriculumCourseRepository;
import com.boogilog.api.roadmap.school.DataStatus;
import com.boogilog.api.roadmap.senior.SeniorService;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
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
    private final TrackCareerCatalog careerCatalog;

    @Transactional(readOnly = true)
    public TrackRecommendationResponse recommend(Long userId, TrackRecommendationRequest req) {
        if (req.admissionUnitId() != null && !unitRepository.existsById(req.admissionUnitId())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "입학 학과를 찾을 수 없어요");
        }
        List<TrackCurriculum> candidates = candidates(req.admissionUnitId());

        List<GradedCourse> graded = gradedCourses(userId, req);
        List<Item> byGrades = TrackScorer.byGrades(graded, candidates);
        List<Item> byCareer = TrackScorer.byCareer(req.careerCategory(), req.interests(),
                req.assessment() == null ? null : req.assessment().topJobs(), candidates, TrackProfile.DEFAULTS);

        TrackRecommendationResponse.Combination combination = TrackScorer.combine(byGrades, byCareer);
        return new TrackRecommendationResponse(byGrades, byCareer, combination, seniors(userId, req, combination),
                preparing(req));
    }

    /**
     * 희망 진로·관심사와 맞지만 교육과정 자료가 아직 없는 트랙. 로드맵을 못 만드니 추천과 섞지 않고 따로 준다.
     * 학과는 고를 수 있는 트랙이 아니라서 입학한 학과일 때만 넣는다.
     */
    private List<Item> preparing(TrackRecommendationRequest req) {
        Set<String> supported = new HashSet<>(curriculumRepository.findUnitIdsWithCurriculum());
        Map<String, String> names = unitRepository.findAll().stream()
                .filter(u -> !supported.contains(u.getUnitId()))
                .filter(u -> "트랙".equals(u.getUnitType()) || u.getUnitId().equals(req.admissionUnitId()))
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
