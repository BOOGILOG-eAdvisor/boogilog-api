package com.boogilog.api.roadmap.check;

import static com.boogilog.api.roadmap.graduation.RequirementKey.EXTRA_POINTS_PER_SEMESTER;

import com.boogilog.api.common.ApiException;
import com.boogilog.api.roadmap.check.RoadmapChecker.Block;
import com.boogilog.api.roadmap.check.RoadmapChecker.Input;
import com.boogilog.api.roadmap.check.RoadmapChecker.Item;
import com.boogilog.api.roadmap.check.RoadmapChecker.Severity;
import com.boogilog.api.roadmap.check.RoadmapChecker.Taken;
import com.boogilog.api.roadmap.check.dto.RoadmapCheckResponse;
import com.boogilog.api.roadmap.completion.CompletionStatus;
import com.boogilog.api.roadmap.completion.CourseCompletion;
import com.boogilog.api.roadmap.completion.CourseCompletionRepository;
import com.boogilog.api.roadmap.completion.ProgramCompletionRepository;
import com.boogilog.api.roadmap.graduation.ExtracurricularCalculator;
import com.boogilog.api.roadmap.graduation.GraduationRuleSet;
import com.boogilog.api.roadmap.graduation.RequirementKey;
import com.boogilog.api.roadmap.graduation.Term;
import com.boogilog.api.roadmap.plan.InitialRoadmapPlanner;
import com.boogilog.api.roadmap.plan.Roadmap;
import com.boogilog.api.roadmap.plan.RoadmapBlockRepository;
import com.boogilog.api.roadmap.plan.RoadmapService;
import com.boogilog.api.roadmap.school.CourseCatalog;
import com.boogilog.api.roadmap.school.CourseCatalogRepository;
import com.boogilog.api.roadmap.school.CourseOffering;
import com.boogilog.api.roadmap.school.CourseOfferingRepository;
import com.boogilog.api.roadmap.school.CoursePrerequisite;
import com.boogilog.api.roadmap.school.CoursePrerequisiteRepository;
import com.boogilog.api.roadmap.school.GraduationRequirement;
import com.boogilog.api.roadmap.school.GraduationRequirementRepository;
import com.boogilog.api.roadmap.student.StudentProfile;
import com.boogilog.api.roadmap.student.StudentProfileRepository;
import com.boogilog.api.roadmap.student.StudentTrackRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class RoadmapCheckService {

    private final RoadmapService roadmapService;
    private final RoadmapBlockRepository blockRepository;
    private final StudentProfileRepository profileRepository;
    private final StudentTrackRepository trackRepository;
    private final CourseCompletionRepository completionRepository;
    private final ProgramCompletionRepository programRepository;
    private final CourseCatalogRepository catalogRepository;
    private final CourseOfferingRepository offeringRepository;
    private final CoursePrerequisiteRepository prerequisiteRepository;
    private final GraduationRequirementRepository requirementRepository;
    private final Clock clock;

    @Transactional(readOnly = true)
    public RoadmapCheckResponse check(Long userId, Long roadmapId) {
        Roadmap roadmap = roadmapService.ownedRoadmap(userId, roadmapId);
        StudentProfile profile = profileRepository.findById(userId)
                .orElseThrow(() -> ApiException.notFound("학적 정보를 찾을 수 없어요. 프로필을 먼저 입력해 주세요"));
        int admissionYear = profile.getAdmissionYear();

        List<CourseCompletion> completions = completionRepository.findByUserIdOrderByAcademicYearAscSemesterAscIdAsc(userId);
        Term current = Term.of(LocalDate.now(clock));
        Term first = InitialRoadmapPlanner.firstPlannableTerm(current, completions);
        int firstSlot = (first.year() - admissionYear) * 2 + (first.semester() - 1);

        String completionType = trackRepository.findByUserIdOrderByTrackSlot(userId).size() >= 2
                ? RequirementKey.DOUBLE_TRACK : null;
        List<GraduationRequirement> requirements = requirementRepository.findAll();
        GraduationRuleSet rules = GraduationRuleSet.from(requirements, admissionYear, profile.getAdmissionUnitId(),
                completionType);

        List<Block> blocks = blockRepository.findByRoadmapIdOrderByTargetYearAscTargetSemesterAscSortOrderAsc(roadmapId)
                .stream()
                .map(b -> new Block(b.getId(), b.getTargetYear(), b.getTargetSemester(), b.getBlockType().name(),
                        b.getCourseCode(), b.getTitle(), b.credits(),
                        b.getPlannedPoints() == null ? 0 : b.getPlannedPoints().doubleValue(), b.getStatus().name()))
                .toList();

        List<Taken> taken = completions.stream()
                .filter(c -> c.getCompletionStatus() == CompletionStatus.IN_PROGRESS
                        || (c.getCompletionStatus() == CompletionStatus.COMPLETED
                        && !"F".equalsIgnoreCase(c.getGradeValue()) && !"NP".equalsIgnoreCase(c.getGradeValue())))
                .map(c -> new Taken(c.getMatchCode(), new Term(c.getAcademicYear(), c.getSemester())))
                .toList();

        // 가장 최근 해의 개설 기록만 본다 (지금은 2026년)
        List<CourseOffering> offerings = offeringRepository.findAll();
        int latestYear = offerings.stream().mapToInt(CourseOffering::getAcademicYear).max().orElse(0);
        Map<String, Set<Integer>> offered = offerings.stream()
                .filter(o -> o.getAcademicYear() == latestYear)
                .collect(Collectors.groupingBy(CourseOffering::getCourseCode,
                        Collectors.mapping(CourseOffering::getSemester, Collectors.toCollection(TreeSet::new))));

        Map<String, List<String>> prerequisites = new HashMap<>();
        prerequisiteRepository.findByVerificationStatus(GraduationRequirement.VERIFIED).forEach(p ->
                prerequisites.computeIfAbsent(p.getCourseCode(), k -> new ArrayList<>()).add(p.getPrerequisiteCode()));

        List<CourseCatalog> catalog = catalogRepository.findAll();
        Map<String, String> names = new HashMap<>();
        catalog.forEach(c -> names.put(c.getCourseCode(), c.getCourseName()));

        ExtracurricularCalculator.Result points = ExtracurricularCalculator.calculate(
                programRepository.findByUserId(userId), current, rules.get(EXTRA_POINTS_PER_SEMESTER));

        List<Item> items = RoadmapChecker.check(new Input(admissionYear, first, blocks, taken, offered,
                names.keySet(), prerequisites, names,
                InitialRoadmapPlanner.semesterCaps(rules, completions, first, firstSlot, null),
                points.carryOver(), rules.get(EXTRA_POINTS_PER_SEMESTER), roadmapService.shortfalls(roadmap)));

        return new RoadmapCheckResponse(roadmap.getId(),
                (int) items.stream().filter(i -> i.severity() == Severity.ERROR).count(),
                (int) items.stream().filter(i -> i.severity() == Severity.WARNING).count(),
                (int) items.stream().filter(i -> i.severity() == Severity.INFO).count(),
                items);
    }
}
