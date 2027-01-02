package com.boogilog.api.roadmap.gened;

import com.boogilog.api.common.ApiException;
import com.boogilog.api.roadmap.completion.CompletionStatus;
import com.boogilog.api.roadmap.completion.CourseCompletion;
import com.boogilog.api.roadmap.completion.CourseCompletionRepository;
import com.boogilog.api.roadmap.gened.GeneralEducationEvaluator.Taken;
import com.boogilog.api.roadmap.gened.GeneralEducationRules.Rule;
import com.boogilog.api.roadmap.gened.dto.GeneralEducationCourseResponse;
import com.boogilog.api.roadmap.gened.dto.GeneralEducationResponse;
import com.boogilog.api.roadmap.plan.BlockStatus;
import com.boogilog.api.roadmap.plan.BlockType;
import com.boogilog.api.roadmap.plan.Roadmap;
import com.boogilog.api.roadmap.plan.RoadmapBlock;
import com.boogilog.api.roadmap.plan.RoadmapBlockRepository;
import com.boogilog.api.roadmap.plan.RoadmapRepository;
import com.boogilog.api.roadmap.school.AcademicUnit;
import com.boogilog.api.roadmap.school.AcademicUnitRepository;
import com.boogilog.api.roadmap.student.StudentProfile;
import com.boogilog.api.roadmap.student.StudentProfileRepository;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 교양 졸업요건 현황과 교양 과목 목록 */
@Service
@RequiredArgsConstructor
public class GeneralEducationService {

    private final GeneralEducationCatalog catalog;
    private final StudentProfileRepository profileRepository;
    private final AcademicUnitRepository unitRepository;
    private final CourseCompletionRepository completionRepository;
    private final RoadmapRepository roadmapRepository;
    private final RoadmapBlockRepository blockRepository;

    /** 교양 과목 목록. category(교필/선필교/일교/일선), area(HUMANITIES...), keyword, recommendableOnly 로 거른다 */
    public List<GeneralEducationCourseResponse> courses(String category, String area, String keyword,
                                                        boolean recommendableOnly) {
        String kw = keyword == null ? "" : keyword.trim().replace(" ", "").toLowerCase();
        return catalog.all().stream()
                .filter(c -> category == null || category.isBlank() || category.equals(c.category()))
                .filter(c -> area == null || area.isBlank() || area.equals(c.area()))
                .filter(c -> !recommendableOnly || c.recommendable())
                .filter(c -> kw.isEmpty() || c.name().replace(" ", "").toLowerCase().contains(kw)
                        || c.code().toLowerCase().contains(kw))
                .sorted(Comparator.comparing(GeneralEducationCatalog.Course::name))
                .map(GeneralEducationService::toResponse)
                .toList();
    }

    static GeneralEducationCourseResponse toResponse(GeneralEducationCatalog.Course c) {
        return new GeneralEducationCourseResponse(c.code(), c.name(), c.credits(), c.category(), c.area(),
                GeneralEducationCatalog.areaName(c.area()), c.areaCandidate(), c.verification(), c.recommendable());
    }

    @Transactional(readOnly = true)
    public GeneralEducationResponse status(Long userId, Long roadmapId) {
        StudentProfile profile = profileRepository.findById(userId)
                .orElseThrow(() -> ApiException.notFound("PROFILE_NOT_FOUND",
                        "학적 정보를 찾을 수 없어요. 프로필을 먼저 입력해 주세요"));
        String unitName = profile.getAdmissionUnitId() == null ? null
                : unitRepository.findById(profile.getAdmissionUnitId()).map(AcademicUnit::getUnitName).orElse(null);
        Rule rule = GeneralEducationRules.select(profile.getAdmissionYear(), unitName);
        List<String> notes = new ArrayList<>();
        notes.add("학교 공식 공개자료 기준 시연용 계산이에요. 최종 졸업 여부는 학교 졸업사정으로 확인하세요");
        if (rule == null) {
            notes.add("2018학번 이전은 교양 기준이 달라 계산하지 않아요");
            return new GeneralEducationResponse(false, null, null, profile.getAdmissionYear(), null, null, null, notes);
        }
        if (unitName != null && unitName.contains("글로벌인재")) {
            notes.add("글로벌인재대학은 교필이 한국어 과목 중심이라 학교 확인이 필요해요");
        }
        notes.add("일반선택 학점이 교양에 얼마나 들어가는지는 학적부 배정에 따라 달라질 수 있어요");

        List<CourseCompletion> completions = completionRepository.findByUserIdOrderByAcademicYearAscSemesterAscIdAsc(userId);
        List<Taken> done = new ArrayList<>();
        List<Taken> withPlan = new ArrayList<>();
        for (CourseCompletion c : completions) {
            Taken t = new Taken(c.getMatchCode(), c.getCourseNameSnapshot(), c.credits(), c.getAcademicYear(),
                    c.getCompletionCategory());
            if (c.getCompletionStatus() == CompletionStatus.COMPLETED) {
                done.add(t);
                withPlan.add(t);
            } else if (c.getCompletionStatus() == CompletionStatus.IN_PROGRESS) {
                withPlan.add(t);
            }
        }
        Set<String> seen = withPlan.stream().map(Taken::code).filter(x -> x != null)
                .map(String::toUpperCase).collect(Collectors.toSet());
        Roadmap roadmap = pickRoadmap(userId, roadmapId);
        if (roadmap != null) {
            for (RoadmapBlock b : blockRepository.findByRoadmapIdOrderByTargetYearAscTargetSemesterAscSortOrderAsc(roadmap.getId())) {
                if (b.getBlockType() != BlockType.COURSE || b.getStatus() == BlockStatus.COMPLETED
                        || b.getCourseCode() == null || !seen.add(b.getCourseCode().toUpperCase())) {
                    continue;
                }
                withPlan.add(new Taken(b.getCourseCode(), b.getTitle(),
                        b.getPlannedCredits() == null ? 0 : b.getPlannedCredits().doubleValue(), null, null));
            }
        }

        return new GeneralEducationResponse(true, rule.id(), rule.label(), profile.getAdmissionYear(), rule.exception(),
                GeneralEducationEvaluator.evaluate(rule, done, catalog),
                GeneralEducationEvaluator.evaluate(rule, withPlan, catalog), notes);
    }

    /** 로드맵 교양 빈칸 하나. title 예: "교필: 사고와 표현", "선필교: 과학기술", "교양 선택" */
    public record Blank(String title, String reason, double credits) {
    }

    /**
     * 들었거나 듣는 중인 과목 기준으로 교양에 남은 것을 빈칸으로 만든다.
     * 교필 → 선필교 영역 → 선필교 학점 → 교양 총학점 순. 학번 기준이 없으면 null (예전 방식으로 채움)
     */
    @Transactional(readOnly = true)
    public List<Blank> blanks(Long userId) {
        StudentProfile profile = profileRepository.findById(userId).orElse(null);
        if (profile == null) {
            return null;
        }
        String unitName = profile.getAdmissionUnitId() == null ? null
                : unitRepository.findById(profile.getAdmissionUnitId()).map(AcademicUnit::getUnitName).orElse(null);
        Rule rule = GeneralEducationRules.select(profile.getAdmissionYear(), unitName);
        if (rule == null) {
            return null;
        }
        List<Taken> taken = new ArrayList<>();
        for (CourseCompletion c : completionRepository.findByUserIdOrderByAcademicYearAscSemesterAscIdAsc(userId)) {
            if (c.getCompletionStatus() == CompletionStatus.COMPLETED
                    || c.getCompletionStatus() == CompletionStatus.IN_PROGRESS) {
                taken.add(new Taken(c.getMatchCode(), c.getCourseNameSnapshot(), c.credits(), c.getAcademicYear(),
                        c.getCompletionCategory()));
            }
        }
        var e = GeneralEducationEvaluator.evaluate(rule, taken, catalog);
        List<Blank> result = new ArrayList<>();
        double planned = 0;
        for (var g : e.requiredGroups()) {
            if (g.done()) {
                continue;
            }
            double credits = g.options().isEmpty() ? 3 : g.options().get(0).credits();
            String names = g.options().stream().map(o -> o.name()).distinct().limit(3)
                    .collect(Collectors.joining(", "));
            result.add(new Blank("교필: " + g.label(), "교양필수 · " + names, credits));
            planned += credits;
        }
        int needAreas = Math.max(0, e.areasMin() - e.areasDone());
        double distribution = e.distributionCredits();
        for (var a : e.areas()) {
            if (needAreas <= 0) {
                break;
            }
            if (!a.done()) {
                result.add(new Blank("선필교: " + shortArea(a.name()), "선택필수교양 · " + a.name() + " 영역 1과목", 3));
                planned += 3;
                distribution += 3;
                needAreas--;
            }
        }
        if (e.distributionCreditsMin() != null) {
            while (distribution < e.distributionCreditsMin()) {
                result.add(new Blank("선필교", "선택필수교양 · " + fmt(e.distributionCreditsMin()) + "학점까지", 3));
                planned += 3;
                distribution += 3;
            }
        }
        double rest = e.totalCreditsMin() - e.totalCredits() - planned;
        while (rest > 0) {
            result.add(new Blank("교양 선택", "교양 총 " + fmt(e.totalCreditsMin()) + "학점까지", 3));
            rest -= 3;
        }
        return result;
    }

    /** "과학기술 상상력" → "과학기술", "인문학적 상상력" → "인문학" */
    static String shortArea(String name) {
        if (name == null) {
            return "";
        }
        return name.replace(" 상상력", "").replace("인문학적", "인문학").replace("사회과학적", "사회과학")
                .replace("융합적", "융합").replace("예술과 스포츠", "예술·스포츠");
    }

    private static String fmt(double v) {
        return v == Math.floor(v) ? String.valueOf((int) v) : String.valueOf(v);
    }

    /** 교양으로 세는 로드맵 빈칸인지 */
    public static boolean isGeneralBlank(String title) {
        return title != null && (title.startsWith("교양") || title.startsWith("교필") || title.startsWith("선필교"));
    }

    private Roadmap pickRoadmap(Long userId, Long roadmapId) {
        List<Roadmap> mine = roadmapRepository.findByUserIdOrderByIdAsc(userId);
        if (roadmapId != null) {
            return mine.stream().filter(r -> r.getId().equals(roadmapId)).findFirst()
                    .orElseThrow(() -> ApiException.notFound("ROADMAP_NOT_FOUND", "로드맵을 찾을 수 없어요"));
        }
        return mine.stream().filter(Roadmap::isPrimary).findFirst().orElse(mine.isEmpty() ? null : mine.get(0));
    }
}
