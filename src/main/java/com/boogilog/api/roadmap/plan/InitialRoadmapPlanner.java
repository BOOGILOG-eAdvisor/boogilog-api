package com.boogilog.api.roadmap.plan;

import static com.boogilog.api.roadmap.graduation.RequirementKey.*;

import com.boogilog.api.roadmap.completion.CompletionStatus;
import com.boogilog.api.roadmap.completion.CourseCompletion;
import com.boogilog.api.roadmap.completion.CourseCompletionService;
import com.boogilog.api.roadmap.graduation.Capstone;
import com.boogilog.api.roadmap.graduation.CreditAnalyzer;
import com.boogilog.api.roadmap.graduation.GraduationGapChecker;
import com.boogilog.api.roadmap.graduation.GraduationRuleSet;
import com.boogilog.api.roadmap.graduation.Term;
import com.boogilog.api.roadmap.graduation.TrackCurriculum;
import com.boogilog.api.roadmap.recommend.Josa;
import com.boogilog.api.roadmap.school.CurriculumCourse;
import com.boogilog.api.roadmap.senior.SeniorCourses.Taken;
import com.boogilog.api.roadmap.gened.GeneralEducationService;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;

/**
 * 초기 로드맵 자동 배치 (순수 로직, DB 없이 테스트 가능). 학기는 1-1 ~ 4-2 의 8칸.
 *
 * 1. 이미 들은 과목(COMPLETED)과 듣는 중인 과목(IN_PROGRESS)을 들은 학기 칸에 그대로 놓는다.
 *    (학년 = 들은 연도 - 입학연도 + 1. 재수강은 마지막 것만, F·NP 는 뺌)
 * 2. 앞으로 채울 칸은 "이번 학기"부터. 이번 학기에 이미 이수 기록이 있으면 다음 학기부터.
 * 3. 남은 전공 과목을 고른다.
 *    ① 전필과 전기를 트랙마다 기준(15·3학점)까지 모자란 만큼만 (1트랙 → 2트랙).
 *       전필은 캡스톤디자인 하나를 먼저, 그다음 권장 학기가 안 지난 과목부터 고른다.
 *    ② 그다음 트랙별로 전선을 트랙 합계(39)를 채울 만큼만 (전기·전필 초과분을 전선으로 인정하지 않는 규칙이면 전선 기준 21도 채움).
 *    두 트랙에 다 있는 과목은 한 번만 넣고 먼저 넣은 트랙에 센다.
 *    전선은 권장 학기가 아직 안 지난 과목을 먼저 고른다. 전선 과목이 동나면 남은 전필로 채운다.
 *    전필도 전선도 권장 학기 조건이 같으면 같은 트랙 선배가 많이 들은 과목(진로가 비슷한 선배는 두 배)을 먼저 고르고, 몇 명이 들었는지 추천 이유에 적는다.
 * 4. 과목을 권장 학기 칸에 넣는다. 권장 학기가 지났으면 같은 학기(1학기/2학기) 중 가장 가까운 앞으로의 칸에,
 *    칸이 학기당 최대 학점(18)을 넘으면 다음 같은 학기 칸으로 민다. 그래도 없으면 아무 빈 칸, 끝까지 없으면 4-2에 넣고 경고.
 *    학기당 최대 학점은 학생이 고른 학점(드롭다운)과 학교 한도(18) 중 작은 값.
 *    단, 채우기 시작하는 첫 학기는 직전 학기 성적우수(평점 4.0 이상, 15학점 이상 취득, F 없음)면 21까지 (그 뒤 학기는 아직 성적을 모르니 18).
 * 5. 교양이 모자라면 "교양 선택" 빈칸(3학점), 졸업학점(130)까지 모자라면 "자유 선택" 빈칸을 앞 학기부터 채운다.
 */
public final class InitialRoadmapPlanner {

    public static final double DEFAULT_MAX_CREDITS = 18;
    public static final double DEFAULT_HONOR_MIN_CREDITS = 15;
    public static final double EMPTY_BLOCK_CREDITS = 3;
    public static final int SLOTS = 8;

    private InitialRoadmapPlanner() {
    }

    public record PlannedBlock(int year, int semester, BlockType blockType, String courseCode, Long courseCompletionId,
                               String title, double credits, BlockStatus status, String reason, String note,
                               String programId, Double points) {

        public PlannedBlock(int year, int semester, BlockType blockType, String courseCode, Long courseCompletionId,
                            String title, double credits, BlockStatus status, String reason, String note) {
            this(year, semester, blockType, courseCode, courseCompletionId, title, credits, status, reason, note,
                    null, null);
        }
    }

    public record Plan(List<PlannedBlock> blocks, List<String> warnings) {
    }

    public static Plan plan(int admissionYear, Term current, List<TrackCurriculum> tracks,
                            List<CourseCompletion> completions, GraduationRuleSet rules,
                            Map<String, Double> creditLookup, boolean fillFuture) {
        return plan(admissionYear, current, tracks, completions, rules, creditLookup, fillFuture, null);
    }

    /** wantedCredits: 학생이 고른 "한 학기에 듣고 싶은 학점" (null 이면 학교 한도까지) */
    public static Plan plan(int admissionYear, Term current, List<TrackCurriculum> tracks,
                            List<CourseCompletion> completions, GraduationRuleSet rules,
                            Map<String, Double> creditLookup, boolean fillFuture, Integer wantedCredits) {
        return plan(admissionYear, current, tracks, completions, rules, creditLookup, fillFuture, wantedCredits,
                Map.of());
    }

    /** seniorTaken: 트랙 id → 과목코드 → 그 과목을 들은 같은 트랙 선배 수 (없으면 선배를 반영하지 않음) */
    public static Plan plan(int admissionYear, Term current, List<TrackCurriculum> tracks,
                            List<CourseCompletion> completions, GraduationRuleSet rules,
                            Map<String, Double> creditLookup, boolean fillFuture, Integer wantedCredits,
                            Map<String, Map<String, Taken>> seniorTaken) {
        return plan(admissionYear, current, tracks, completions, rules, creditLookup, fillFuture, wantedCredits,
                seniorTaken, null);
    }

    /** generalBlanks: 교양 빈칸 (교필·선필교·교양 선택). null 이면 교양 학점만 보고 "교양 선택"으로 채운다 */
    public static Plan plan(int admissionYear, Term current, List<TrackCurriculum> tracks,
                            List<CourseCompletion> completions, GraduationRuleSet rules,
                            Map<String, Double> creditLookup, boolean fillFuture, Integer wantedCredits,
                            Map<String, Map<String, Taken>> seniorTaken,
                            List<GeneralEducationService.Blank> generalBlanks) {
        List<PlannedBlock> blocks = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        double maxCredits = rules.get(MAX_CREDITS_PER_SEMESTER) != null
                ? rules.get(MAX_CREDITS_PER_SEMESTER) : DEFAULT_MAX_CREDITS;
        double[] load = new double[SLOTS];

        // 1. 들은 과목·듣는 중인 과목
        Set<String> taken = new HashSet<>();
        List<CourseCompletion> history = new ArrayList<>(CreditAnalyzer.latestCompleted(completions));
        history.removeIf(c -> isFail(c.getGradeValue()));
        completions.stream().filter(c -> c.getCompletionStatus() == CompletionStatus.IN_PROGRESS)
                .forEach(history::add);
        history.sort(Comparator.comparing(CourseCompletion::getAcademicYear)
                .thenComparing(CourseCompletion::getSemester).thenComparing(c -> c.getId() == null ? 0 : c.getId()));
        for (CourseCompletion c : history) {
            taken.add(c.getMatchCode());
            int year = Math.min(4, c.getAcademicYear() - admissionYear + 1);
            if (year < 1) {
                continue;
            }
            double credits = CourseCompletionService.creditsOf(c, creditLookup);
            load[slot(year, c.getSemester())] += credits;
            BlockStatus status = c.getCompletionStatus() == CompletionStatus.IN_PROGRESS
                    ? BlockStatus.IN_PROGRESS : BlockStatus.COMPLETED;
            blocks.add(new PlannedBlock(year, c.getSemester(), BlockType.COURSE, c.getMatchCode(), c.getId(),
                    c.getCourseNameSnapshot(), credits, status, null, null));
        }
        if (!fillFuture) {
            return new Plan(blocks, warnings);
        }

        // 2. 앞으로 채울 첫 칸
        Term startTerm = firstPlannableTerm(current, history);
        int start = slot(startTerm.year() - admissionYear + 1, startTerm.semester());
        if (start >= SLOTS) {
            warnings.add("4학년 2학기가 지나서 앞으로 채울 학기가 없어요");
            return new Plan(blocks, warnings);
        }
        final int firstSlot = Math.max(0, start);

        // 학기별 최대 학점: 학교 한도(18) 안에서 학생이 고른 학점. 첫 학기만 직전 학기 성적우수면 21까지
        double[] cap = semesterCaps(rules, completions, startTerm, firstSlot, wantedCredits);
        boolean honor = isHonor(rules, completions, startTerm);
        if (honor && cap[firstSlot] > maxCredits) {
            warnings.add("직전 학기 성적우수(" + honorCondition(rules) + ")라서 " + year(firstSlot) + "학년 "
                    + semester(firstSlot) + "학기는 " + (int) cap[firstSlot] + "학점까지 넣었어요");
        }
        if (wantedCredits != null && wantedCredits > maxCredits) {
            warnings.add(honor
                    ? "학기당 " + (int) maxCredits + "학점을 넘는 건 직전 학기 성적으로 확인되는 첫 학기만 가능해서, 그 뒤 학기는 "
                            + (int) maxCredits + "학점으로 계획했어요"
                    : wantedCredits + "학점은 직전 학기 성적우수(" + honorCondition(rules) + ")일 때만 들을 수 있어서 "
                            + (int) maxCredits + "학점으로 계획했어요");
        }

        // 3. 남은 전공 과목 고르기 (수강 중인 과목은 들은 것으로 보고 계산)
        CreditAnalyzer.Result done = CreditAnalyzer.analyze(GraduationGapChecker.assumeCompleted(completions, List.of(), creditLookup), tracks, rules,
                creditLookup);
        Set<String> chosen = new HashSet<>();
        List<Candidate> core = new ArrayList<>();
        List<Candidate> electives = new ArrayList<>();
        double[] plannedCore = new double[tracks.size()];
        // 3-1. 모든 트랙의 모자란 전필·전기를 먼저 고른다 (다른 트랙 전선으로 먼저 잡히지 않게)
        for (int i = 0; i < tracks.size(); i++) {
            Map<String, Taken> popular = seniorTaken.getOrDefault(tracks.get(i).unitId(), Map.of());
            double foundationGap = remainingOf(done.tracks().get(i), "전기");
            Set<String> have = new HashSet<>(taken);
            have.addAll(chosen);
            List<CurriculumCourse> picked = new ArrayList<>(pickRequired(tracks.get(i), tracks, have,
                    done.tracks().get(i).remainingOf("전필"), rules, firstSlot, code -> false,
                    code -> popular.getOrDefault(code, Taken.NONE).weight()));
            for (CurriculumCourse cc : tracks.get(i).byCode().values()) {
                if (foundationGap > 0 && "전기".equals(cc.getCompletionCategory())
                        && !have.contains(cc.getCourseCode())) {
                    picked.add(cc);
                    foundationGap -= cc.getCredits().doubleValue();
                }
            }
            for (CurriculumCourse cc : picked) {
                core.add(new Candidate(tracks.get(i), cc));
                chosen.add(cc.getCourseCode());
                plannedCore[i] += cc.getCredits().doubleValue();
            }
        }
        // 3-2. 전선은 트랙 합계를 채울 만큼만
        Double trackRequired = rules.get(TRACK_CREDITS);
        for (int i = 0; i < tracks.size(); i++) {
            TrackCurriculum t = tracks.get(i);
            Map<String, Taken> popular = seniorTaken.getOrDefault(t.unitId(), Map.of());
            if (trackRequired == null) {
                warnings.add(t.name() + " 이수학점 기준이 확인 전이라 전선은 넣지 않았어요");
                continue;
            }
            double electiveNeed = trackRequired - done.tracks().get(i).earned() - plannedCore[i];
            if (!rules.coreExcessCountsAsElective()) {
                // 초과분을 인정하지 않으면 합계가 찼어도 전선은 따로 채워야 한다
                electiveNeed = Math.max(electiveNeed, remainingOf(done.tracks().get(i), "전선"));
            }
            List<CurriculumCourse> options = t.byCode().values().stream()
                    .filter(cc -> countsAsElective(cc, rules))
                    .filter(cc -> !taken.contains(cc.getCourseCode()) && !chosen.contains(cc.getCourseCode()))
                    .sorted(Comparator.comparingInt((CurriculumCourse cc) -> "전선".equals(cc.getCompletionCategory()) ? 0 : 1)
                            .thenComparingInt(cc -> recommendedSlot(cc) < firstSlot ? 1 : 0)
                            .thenComparingInt(cc -> -popular.getOrDefault(cc.getCourseCode(), Taken.NONE).weight())
                            .thenComparingInt(InitialRoadmapPlanner::recommendedSlot))
                    .toList();
            for (CurriculumCourse cc : options) {
                if (electiveNeed <= 0) {
                    break;
                }
                electives.add(new Candidate(t, cc));
                chosen.add(cc.getCourseCode());
                electiveNeed -= cc.getCredits().doubleValue();
            }
            if (electiveNeed > 0) {
                warnings.add(t.byCode().isEmpty()
                        ? Josa.attach(t.name(), "은", "는") + " 아직 준비 중이라 전공 과목을 채우지 못했어요"
                        : t.name() + " 교육과정 과목만으로는 " + (int) electiveNeed + "학점이 모자라요");
            }
        }

        // 4. 칸에 넣기: 필수(전기·전필) 먼저, 권장 학기 순
        // 권장 학기가 같으면 선배가 많이 들은 과목이 먼저 자리를 잡는다
        Comparator<Candidate> byRecommended = Comparator.comparingInt((Candidate c) -> recommendedSlot(c.course()))
                .thenComparingInt(c -> -seniorTaken.getOrDefault(c.track().unitId(), Map.of())
                        .getOrDefault(c.course().getCourseCode(), Taken.NONE).weight());
        List<Candidate> ordered = new ArrayList<>(core.stream().sorted(byRecommended).toList());
        ordered.addAll(electives.stream().sorted(byRecommended).toList());
        int overflow = 0;
        for (Candidate c : ordered) {
            CurriculumCourse cc = c.course();
            double credits = cc.getCredits().doubleValue();
            int wanted = recommendedSlot(cc);
            int preferred = Math.max(firstSlot, wanted);
            int slot = findSlot(load, preferred, cc.getRecommendedSemester(), credits, cap);
            String reason = c.track().name() + " " + cc.getCompletionCategory() + " · 권장 "
                    + cc.getRecommendedYear() + "학년 " + cc.getRecommendedSemester() + "학기"
                    + seniorReason(seniorTaken.getOrDefault(c.track().unitId(), Map.of()).get(cc.getCourseCode()));
            String note = null;
            if (slot < 0) {
                slot = SLOTS - 1;
                overflow++;
                note = "학기 학점 한도를 넘어요. 다른 학기로 옮겨 주세요";
            } else if (slot != wanted) {
                note = wanted < firstSlot ? "권장 학기가 지나서 가장 가까운 학기로 옮겼어요"
                        : "권장 학기 학점이 꽉 차서 옮겼어요";
            }
            load[slot] += credits;
            blocks.add(new PlannedBlock(year(slot), semester(slot), BlockType.COURSE, cc.getCourseCode(), null,
                    cc.getReportedCourseName(), credits, BlockStatus.PLANNED, reason, note));
        }
        if (overflow > 0) {
            warnings.add(overflow + "과목은 학기 학점 한도 때문에 4학년 2학기에 몰아 넣었어요. 직접 옮겨 주세요");
        }

        // 5. 교양·자유 선택 빈칸
        double plannedMajor = ordered.stream().mapToDouble(c -> c.course().getCredits().doubleValue()).sum();
        double generalGap = generalBlanks != null
                ? generalBlanks.stream().mapToDouble(GeneralEducationService.Blank::credits).sum()
                : gap(rules.get(GENERAL_CREDITS), done.generalCredits());
        double totalGap = gap(rules.get(TOTAL_CREDITS), done.earnedCredits() + plannedMajor + Math.max(0, generalGap));
        int freeBlocks = (int) Math.ceil(totalGap / EMPTY_BLOCK_CREDITS);
        if (generalBlanks != null) {
            for (GeneralEducationService.Blank b : generalBlanks) {
                fillEmpty(blocks, load, firstSlot, cap, 1, b.title(), b.reason(), b.credits());
            }
        } else {
            int generalBlocks = (int) Math.ceil(generalGap / EMPTY_BLOCK_CREDITS);
            fillEmpty(blocks, load, firstSlot, cap, generalBlocks, "교양 선택",
                    "교양 " + (int) generalGap + "학점 더 필요");
        }
        fillEmpty(blocks, load, firstSlot, cap, freeBlocks, "자유 선택",
                "졸업학점까지 " + (int) totalGap + "학점 더 필요 (교양·전공 아무거나)");
        // 못 넣은 빈칸은 졸업요건 부족(shortfalls)으로 따로 알려 준다
        return new Plan(blocks, warnings);
    }

    /** 예: " · 같은 트랙 선배 12명 중 9명이 수강" */
    private static String seniorReason(Taken taken) {
        return taken == null || taken.total() == 0 ? ""
                : " · 같은 트랙 선배 " + taken.seniors() + "명 중 " + taken.total() + "명이 수강";
    }

    /**
     * 안 들은 전필 중 gap 학점만큼만 고른다. 캡스톤디자인이 없으면 gap 을 다 채웠어도 하나는 꼭 고른다. gap 이 null 이면 확인된 기준이 없는 것이라 전부.
     * 순서: 캡스톤디자인 하나 → 열리는 과목 → 권장 학기가 안 지난 과목 → 선배가 많이 들은 과목(popularity) → 이른 학기.
     */
    public static List<CurriculumCourse> pickRequired(TrackCurriculum track, List<TrackCurriculum> all,
                                                      Set<String> have, Double gap, GraduationRuleSet rules,
                                                      int firstSlot, Predicate<String> notOffered,
                                                      ToIntFunction<String> popularity) {
        List<CurriculumCourse> options = new ArrayList<>(track.byCode().values().stream()
                .filter(cc -> "전필".equals(cc.getCompletionCategory()) && !have.contains(cc.getCourseCode())).toList());
        if (gap == null) {
            return options;
        }
        options.sort(Comparator.comparingInt((CurriculumCourse cc) -> notOffered.test(cc.getCourseCode()) ? 1 : 0)
                .thenComparingInt(cc -> recommendedSlot(cc) < firstSlot ? 1 : 0)
                .thenComparingInt(cc -> -popularity.applyAsInt(cc.getCourseCode()))
                .thenComparingInt(InitialRoadmapPlanner::recommendedSlot));
        List<CurriculumCourse> picked = new ArrayList<>();
        if (!Capstone.missing(all, have, rules).isEmpty()) {
            options.stream().filter(Capstone::isCapstone).findFirst().ifPresent(picked::add);
            options.removeAll(picked);
            gap -= picked.stream().mapToDouble(cc -> cc.getCredits().doubleValue()).sum();
        }
        for (CurriculumCourse cc : options) {
            if (gap <= 0) {
                break;
            }
            picked.add(cc);
            gap -= cc.getCredits().doubleValue();
        }
        return picked;
    }

    /** 전선 학점을 채울 수 있는 과목: 전선, 그리고 초과분을 인정하면 남은 전필도 */
    public static boolean countsAsElective(CurriculumCourse cc, GraduationRuleSet rules) {
        return "전선".equals(cc.getCompletionCategory())
                || "전필".equals(cc.getCompletionCategory()) && rules.coreExcessCountsAsElective();
    }

    private record Candidate(TrackCurriculum track, CurriculumCourse course) {
    }

    /** 같은 학기(1·2) 칸 중 preferred 이후 → 아무 칸 preferred 이후 → 없으면 -1 */
    private static int findSlot(double[] load, int preferred, int semester, double credits, double[] cap) {
        for (int s = preferred; s < SLOTS; s++) {
            if (semester(s) == semester && load[s] + credits <= cap[s]) {
                return s;
            }
        }
        for (int s = preferred; s < SLOTS; s++) {
            if (load[s] + credits <= cap[s]) {
                return s;
            }
        }
        return -1;
    }

    /** 빈칸을 앞 학기부터 한 칸씩 돌아가며 넣는다. 못 넣은 개수를 돌려준다 */
    public static int fillEmpty(List<PlannedBlock> blocks, double[] load, int start, double[] cap, int count,
                                 String title, String reason) {
        return fillEmpty(blocks, load, start, cap, count, title, reason, EMPTY_BLOCK_CREDITS);
    }

    public static int fillEmpty(List<PlannedBlock> blocks, double[] load, int start, double[] cap, int count,
                                 String title, String reason, double credits) {
        int placed = 0;
        while (placed < count) {
            int best = -1;
            for (int s = start; s < SLOTS; s++) {
                if (load[s] + credits <= cap[s] && (best < 0 || load[s] < load[best])) {
                    best = s;
                }
            }
            if (best < 0) {
                break;
            }
            load[best] += credits;
            blocks.add(new PlannedBlock(year(best), semester(best), BlockType.EMPTY, null, null, title,
                    credits, BlockStatus.PLANNED, reason, "과목을 골라 채우세요"));
            placed++;
        }
        return count - placed;
    }

    /** 앞으로 계획할 첫 학기: 이번 학기에 이수 기록(들음·듣는 중)이 있으면 다음 학기, 없으면 이번 학기 */
    public static Term firstPlannableTerm(Term current, List<CourseCompletion> completions) {
        boolean hasRecords = completions.stream()
                .filter(c -> c.getCompletionStatus() != CompletionStatus.FAILED)
                .anyMatch(c -> c.getAcademicYear() == current.year() && c.getSemester() == current.semester());
        return hasRecords ? current.next() : current;
    }

    /**
     * 학기별 최대 학점 (8칸). 학생이 고른 학점과 학교 한도 중 작은 값.
     * 첫 계획 학기만 직전 학기가 성적우수면 성적우수 한도까지.
     */
    public static double[] semesterCaps(GraduationRuleSet rules, List<CourseCompletion> completions,
                                        Term firstTerm, int firstSlot, Integer wantedCredits) {
        double maxCredits = rules.get(MAX_CREDITS_PER_SEMESTER) != null
                ? rules.get(MAX_CREDITS_PER_SEMESTER) : DEFAULT_MAX_CREDITS;
        double[] cap = new double[SLOTS];
        java.util.Arrays.fill(cap, Math.min(wantedCredits == null ? maxCredits : wantedCredits, maxCredits));
        if (firstSlot >= 0 && firstSlot < SLOTS && isHonor(rules, completions, firstTerm)) {
            double honorMax = rules.get(HONOR_MAX_CREDITS_PER_SEMESTER);
            cap[firstSlot] = Math.min(wantedCredits == null ? honorMax : wantedCredits, honorMax);
        }
        return cap;
    }

    /** 직전 학기 성적우수: 평점 기준 이상, 기준 학점 이상 취득, F 없음을 모두 채워야 한다 */
    public static boolean isHonor(GraduationRuleSet rules, List<CourseCompletion> completions, Term firstTerm) {
        Double honorGpa = rules.get(HONOR_GPA_THRESHOLD);
        Double honorMax = rules.get(HONOR_MAX_CREDITS_PER_SEMESTER);
        Term previous = firstTerm.previous();
        Double prevGpa = termGpa(completions, previous);
        return honorGpa != null && honorMax != null && prevGpa != null && prevGpa >= honorGpa
                && termCredits(completions, previous) >= honorMinCredits(rules) && !hasF(completions, previous);
    }

    private static double honorMinCredits(GraduationRuleSet rules) {
        Double min = rules.get(HONOR_MIN_CREDITS);
        return min == null ? DEFAULT_HONOR_MIN_CREDITS : min;
    }

    /** 화면 안내에 쓰는 성적우수 조건 */
    private static String honorCondition(GraduationRuleSet rules) {
        Double gpa = rules.get(HONOR_GPA_THRESHOLD);
        return (gpa == null ? "" : "평점 " + gpa + " 이상, ") + (int) honorMinCredits(rules) + "학점 이상 취득, F 없음";
    }

    /** 그 학기에 통과한 학점 (P 포함, F·NP 제외) */
    private static double termCredits(List<CourseCompletion> completions, Term term) {
        return completions.stream().filter(c -> isIn(c, term))
                .filter(c -> c.getCompletionStatus() == CompletionStatus.COMPLETED && !isFail(c.getGradeValue()))
                .mapToDouble(CourseCompletion::credits).sum();
    }

    private static boolean hasF(List<CourseCompletion> completions, Term term) {
        return completions.stream().filter(c -> isIn(c, term))
                .anyMatch(c -> c.getCompletionStatus() == CompletionStatus.FAILED
                        || "F".equalsIgnoreCase(c.getGradeValue()));
    }

    private static boolean isIn(CourseCompletion c, Term term) {
        return c.getAcademicYear() == term.year() && c.getSemester() == term.semester();
    }

    /** 그 학기에 성적이 나온 과목들의 평점 (없으면 null) */
    static Double termGpa(List<CourseCompletion> completions, Term term) {
        double points = 0;
        double credits = 0;
        for (CourseCompletion c : completions) {
            if (c.getCompletionStatus() != CompletionStatus.COMPLETED || c.getEarnedCredits() == null
                    || !isIn(c, term)) {
                continue;
            }
            var gp = com.boogilog.api.roadmap.completion.GradePoint.of(c.getGradeValue());
            if (gp.isPresent()) {
                points += gp.get() * c.credits();
                credits += c.credits();
            }
        }
        return credits == 0 ? null : Math.round(points / credits * 100) / 100.0;
    }

    private static double remainingOf(CreditAnalyzer.TrackProgress p, String category) {
        Double remaining = p.remainingOf(category);
        return remaining == null ? 0 : remaining;
    }

    private static boolean isFail(String grade) {
        return "F".equalsIgnoreCase(grade) || "NP".equalsIgnoreCase(grade);
    }

    private static double gap(Double required, double have) {
        return required == null ? 0 : Math.max(0, required - have);
    }

    public static int recommendedSlot(CurriculumCourse cc) {
        return slot(cc.getRecommendedYear(), cc.getRecommendedSemester());
    }

    public static int slot(int year, int semester) {
        return (year - 1) * 2 + (semester - 1);
    }

    public static int year(int slot) {
        return slot / 2 + 1;
    }

    public static int semester(int slot) {
        return slot % 2 + 1;
    }
}
