package com.boogilog.api.member.banner;

import com.boogilog.api.hompy.goal.Goal;
import com.boogilog.api.hompy.goal.GoalRepository;
import com.boogilog.api.hompy.question.QuestionRepository;
import com.boogilog.api.member.banner.dto.BannerResponse;
import com.boogilog.api.member.calendar.AcademicCalendar;
import com.boogilog.api.member.calendar.AcademicCalendarRepository;
import com.boogilog.api.member.dashboard.DashboardService;
import com.boogilog.api.member.dashboard.dto.DashboardResponse;
import com.boogilog.api.roadmap.graduation.CreditAnalyzer.MissingCourse;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 메인 배너 추천. 내 데이터(학사일정·목표·전공필수·비교과·질문함)를 규칙으로 살펴서
 * "지금 챙기면 좋은 것"을 급한 순서로 최대 6장 만든다. 숫자는 전부 실제 데이터에서 가져오고 지어내지 않는다.
 * 블록 하나가 실패해도 나머지는 보여 주려고 트랜잭션으로 묶지 않았다 (DashboardService와 같은 이유).
 */
@Service
@RequiredArgsConstructor
public class BannerService {

    private static final int MAX_BANNERS = 6;
    private static final DateTimeFormatter MD = DateTimeFormatter.ofPattern("MM.dd");

    private final AcademicCalendarRepository calendarRepository;
    private final GoalRepository goalRepository;
    private final QuestionRepository questionRepository;
    private final DashboardService dashboardService;

    private record Scored(int urgency, BannerResponse banner) {
    }

    public List<BannerResponse> banners(Long userId) {
        LocalDate today = LocalDate.now();
        List<Scored> all = new ArrayList<>();
        calendar(today, all);
        goals(userId, today, all);
        questions(userId, all);
        DashboardResponse dash = dashboardService.dashboard(userId);
        courses(dash, all);
        programs(dash, all);
        if (all.isEmpty()) {
            all.add(new Scored(999, new BannerResponse("START", "내 4년 로드맵을\n만들어 볼까요?",
                    "트랙과 들은 과목을 넣으면 학기별 추천 로드맵을 만들어 줘요.",
                    "로드맵 만들기", "/v2/roadmap", "시작하기", List.of("아직 추천할 데이터가 없어요"))));
        }
        return all.stream()
                .sorted(Comparator.comparingInt(Scored::urgency))
                .limit(MAX_BANNERS)
                .map(Scored::banner)
                .toList();
    }

    /** 30일 안에 시작하는 학사일정 2개 */
    private void calendar(LocalDate today, List<Scored> out) {
        for (AcademicCalendar c : calendarRepository.findByStartsOnBetweenOrderByStartsOnAsc(today, today.plusDays(30))
                .stream().limit(2).toList()) {
            long d = ChronoUnit.DAYS.between(today, c.getStartsOn());
            String[] cta = switch (c.getKind()) {
                case "GRADE" -> new String[]{"이수 입력 미리 보기", "/v2/record"};
                case "REGISTER" -> new String[]{"과목 찾기", "/v2/courses"};
                case "TRACK" -> new String[]{"로드맵 보기", "/v2/roadmap"};
                default -> new String[]{"비교과 보기", "/v2/programs"};
            };
            List<String> basis = new ArrayList<>(List.of("학사일정 · " + c.getTitle() + " " + c.getStartsOn().format(MD)));
            if (c.getNote() != null) {
                basis.add(c.getNote());
            }
            out.add(new Scored((int) d, new BannerResponse("CALENDAR",
                    c.getTitle() + "\n" + dday(d),
                    c.getTitle() + "이(가) " + c.getStartsOn().format(MD) + "에 시작해요. 미리 챙겨 두세요.",
                    cta[0], cta[1], dday(d), basis)));
        }
    }

    /** 마감이 가장 가까운, 아직 못 끝낸 목표 1개 */
    private void goals(Long userId, LocalDate today, List<Scored> out) {
        goalRepository.findByUserIdOrderByIdAsc(userId).stream()
                .filter(g -> g.getDueDate() != null && !g.getDueDate().isBefore(today) && g.getProgress() < 100)
                .min(Comparator.comparing(Goal::getDueDate))
                .ifPresent(g -> {
                    long d = ChronoUnit.DAYS.between(today, g.getDueDate());
                    out.add(new Scored((int) d + 1, new BannerResponse("GOAL",
                            g.getTitle() + " 목표 " + g.getProgress() + "%,\n" + dday(d) + " 남았어요",
                            "내 목표 '" + g.getTitle() + "' 마감이 " + g.getDueDate().format(MD) + "이고 지금 " + g.getProgress() + "%예요.",
                            "내 목표 보기", "/v2/home", g.getTitle() + " " + dday(d),
                            List.of("내 목표 · " + g.getTitle() + " " + g.getProgress() + "%", "마감 " + g.getDueDate().format(MD)))));
                });
    }

    private void questions(Long userId, List<Scored> out) {
        long open = questionRepository.countByOwnerUserIdAndHiddenFalseAndAnswerIsNull(userId);
        if (open > 0) {
            out.add(new Scored(20, new BannerResponse("QUESTION",
                    "답변 기다리는 질문이\n" + open + "개 있어요",
                    "내 부기홈 질문함에 아직 답하지 않은 질문이 " + open + "개 있어요.",
                    "질문함 가기", "/v2/home", "질문 " + open, List.of("질문함 · 답변 전 " + open + "개"))));
        }
    }

    private void courses(DashboardResponse dash, List<Scored> out) {
        if (dash.academic() == null || dash.academic().missingRequiredCourses().isEmpty()) {
            return;
        }
        List<MissingCourse> missing = dash.academic().missingRequiredCourses();
        String names = missing.stream().limit(3).map(MissingCourse::name).collect(Collectors.joining(", "));
        Double remaining = dash.academic().remainingCredits();
        out.add(new Scored(40, new BannerResponse("COURSE",
                "아직 안 들은 전공필수\n" + missing.size() + "과목",
                names + (missing.size() > 3 ? " 외 " + (missing.size() - 3) + "과목" : "") + "을(를) 로드맵에 넣어 두세요.",
                "로드맵에 넣기", "/v2/roadmap",
                remaining == null ? "전필 " + missing.size() : "졸업까지 " + Math.round(remaining) + "학점",
                missing.stream().limit(3).map(m -> m.track() + " 전필 · " + m.name()).toList())));
    }

    private void programs(DashboardResponse dash, List<Scored> out) {
        if (dash.programs() == null || dash.programs().items().isEmpty()) {
            return;
        }
        DashboardResponse.ProgramAlert first = dash.programs().items().get(0);
        DashboardResponse.Programs p = dash.programs();
        List<String> basis = new ArrayList<>(List.of(first.reason()));
        basis.add("비교과 " + Math.round(p.recognizedPoints()) + "P" + (p.requiredPoints() == null ? "" : " / " + Math.round(p.requiredPoints()) + "P"));
        out.add(new Scored(50, new BannerResponse("PROGRAM",
                first.program().name() + "\n관심사 맞춤 비교과",
                first.reason() + (p.remainingPoints() == null ? "" : ". 졸업까지 비교과 " + Math.round(p.remainingPoints()) + "P 남았어요") + ".",
                "비교과 보기", "/v2/programs",
                p.requiredPoints() == null ? "비교과" : Math.round(p.recognizedPoints()) + "P / " + Math.round(p.requiredPoints()) + "P",
                basis)));
    }

    private static String dday(long d) {
        return d == 0 ? "D-day" : "D-" + d;
    }
}
