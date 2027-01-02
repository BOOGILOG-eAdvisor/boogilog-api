package com.boogilog.api.ai;

import com.boogilog.api.common.ApiException;
import com.boogilog.api.roadmap.gened.GeneralEducationService;
import com.boogilog.api.roadmap.gened.dto.GeneralEducationResponse;
import com.boogilog.api.roadmap.graduation.AcademicSummaryService;
import com.boogilog.api.roadmap.graduation.dto.AcademicSummaryResponse;
import com.boogilog.api.roadmap.school.ProgramSearchService;
import com.boogilog.api.roadmap.school.dto.ProgramResponse;
import com.boogilog.api.roadmap.student.StudentProfile;
import com.boogilog.api.roadmap.student.StudentProfileRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;

/**
 * AI 추천. Gemini 가 안 되면(키 없음·한도·오류) 규칙 기반 결과를 같은 모양으로 준다 (source 로 구분).
 * 이름·학번·이메일은 보내지 않는다. 과목·비교과는 우리가 준 목록 안에서만 고르게 한다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AiService {

    public record Item(String kind, String title, String why, String action, String href) {}
    public record Path(String path, String why) {}
    public record Advice(String source, String headline, List<Item> items, List<Path> paths, Instant createdAt) {}
    public record PortfolioText(String source, String intro, List<String> strengths) {}

    private static final Duration CACHE = Duration.ofHours(6);
    private static final Duration REFRESH_GAP = Duration.ofSeconds(30);

    private final GeminiClient gemini;
    private final StudentProfileRepository profileRepository;
    private final AcademicSummaryService summaryService;
    private final GeneralEducationService geService;
    private final ProgramSearchService programSearch;
    private final Map<Long, Advice> cache = new ConcurrentHashMap<>();

    public Advice advice(Long userId, boolean refresh) {
        Advice hit = cache.get(userId);
        if (hit != null) {
            Duration age = Duration.between(hit.createdAt(), Instant.now());
            if (!refresh && age.compareTo(CACHE) < 0 || refresh && age.compareTo(REFRESH_GAP) < 0) {
                return hit;
            }
        }
        StudentProfile p = profileRepository.findById(userId)
                .orElseThrow(() -> ApiException.notFound("PROFILE_NOT_FOUND", "학적 정보를 먼저 입력해 주세요"));
        AcademicSummaryResponse s = safe(() -> summaryService.summarize(userId));
        GeneralEducationResponse ge = safe(() -> geService.status(userId, null));
        List<ProgramResponse> programs = programsFor(p);

        Advice result = askGemini(p, s, ge, programs).orElseGet(() -> rules(p, s, ge, programs));
        cache.put(userId, result);
        return result;
    }

    private Optional<Advice> askGemini(StudentProfile p, AcademicSummaryResponse s, GeneralEducationResponse ge,
                                       List<ProgramResponse> programs) {
        if (!gemini.enabled()) {
            return Optional.empty();
        }
        StringBuilder ctx = new StringBuilder();
        ctx.append("학생: ").append(p.getAdmissionYear()).append("학번, ").append(p.getCurrentGrade()).append("학년\n");
        ctx.append("희망 진로: ").append(nz(p.getDesiredCareer())).append("\n관심사: ").append(nz(p.getInterests())).append("\n");
        if (s != null) {
            ctx.append("트랙: ").append(nz(s.track1())).append(" / ").append(nz(s.track2())).append("\n");
            ctx.append("졸업학점: ").append(s.earnedCredits()).append(" / ").append(s.requiredCredits()).append("\n");
            ctx.append("비교과 포인트: ").append(s.recognizedTotal()).append(" / ").append(s.requiredExtracurricularPoints()).append("\n");
            ctx.append("남은 전공필수: ").append(s.missingRequiredCourses().stream().limit(12)
                    .map(m -> m.name() + "(" + m.track() + ")").collect(Collectors.joining(", "))).append("\n");
        }
        if (ge != null && ge.current() != null) {
            ctx.append("교양 부족: ").append(String.join(", ", ge.current().shortfalls())).append("\n");
        }
        ctx.append("비교과 후보(이 안에서만 고르기, id|이름|포인트):\n");
        programs.forEach(x -> ctx.append("- ").append(x.programId()).append("|").append(x.name()).append("|")
                .append(nz(x.points())).append("\n"));
        String system = "너는 한성대학교 진로·학업 코치야. 학생 정보를 보고 다음 학기에 할 일을 추천해. "
                + "과목은 '남은 전공필수'나 '교양 부족'에 있는 것만, 비교과는 후보 목록 id 안에서만 골라. 없는 과목·프로그램을 지어내지 마. "
                + "자격증은 진로와 맞는 국가·민간 자격증 이름만 써. 문장은 짧은 존댓말, 이모지 금지. "
                + "JSON만 출력: {\"headline\":\"한 줄\",\"items\":[{\"kind\":\"COURSE|GE|PROGRAM|CERT|CAREER\",\"title\":\"\",\"why\":\"한 문장\",\"action\":\"짧은 할 일\",\"programId\":\"PROGRAM일 때만\"}],"
                + "\"paths\":[{\"path\":\"졸업 후 진로(취업 직무 또는 대학원 분야)\",\"why\":\"한 문장\"}]} items 4~6개, paths 2~3개.";
        return gemini.json(system, ctx.toString()).map(j -> {
            List<Item> items = new ArrayList<>();
            Map<String, ProgramResponse> byId = programs.stream()
                    .collect(Collectors.toMap(ProgramResponse::programId, x -> x, (a, b) -> a, LinkedHashMap::new));
            for (JsonNode n : j.path("items")) {
                String kind = n.path("kind").asString("CAREER");
                String title = n.path("title").asString("");
                if (title.isBlank()) {
                    continue;
                }
                String href = switch (kind) {
                    case "COURSE", "GE" -> "/v2/roadmap";
                    case "PROGRAM" -> "/v2/programs";
                    case "CERT" -> "/v2/certs";
                    default -> "/v2/portfolio";
                };
                if ("PROGRAM".equals(kind)) {
                    ProgramResponse pr = byId.get(n.path("programId").asString(""));
                    if (pr == null) {
                        continue; // 목록에 없는 프로그램은 버린다
                    }
                    title = pr.name();
                }
                items.add(new Item(kind, title, n.path("why").asString(""), n.path("action").asString(""), href));
            }
            List<Path> paths = new ArrayList<>();
            for (JsonNode n : j.path("paths")) {
                paths.add(new Path(n.path("path").asString(""), n.path("why").asString("")));
            }
            return items.isEmpty() ? null : new Advice("AI", j.path("headline").asString("다음 학기 추천"),
                    items.stream().limit(6).toList(), paths.stream().limit(3).toList(), Instant.now());
        });
    }

    private Advice rules(StudentProfile p, AcademicSummaryResponse s, GeneralEducationResponse ge,
                         List<ProgramResponse> programs) {
        List<Item> items = new ArrayList<>();
        if (s != null) {
            s.missingRequiredCourses().stream().limit(2).forEach(m -> items.add(new Item("COURSE", m.name(),
                    m.track() + " 전공필수가 아직 남았어요", "로드맵에 넣기", "/v2/roadmap")));
        }
        if (ge != null && ge.current() != null) {
            ge.current().shortfalls().stream().limit(2).forEach(x -> items.add(new Item("GE", x, "교양 졸업요건",
                    "교양 과목 고르기", "/v2/roadmap")));
        }
        programs.stream().limit(2).forEach(x -> items.add(new Item("PROGRAM", x.name(),
                "희망 진로·관심사와 맞는 비교과", "신청 기간 확인", "/v2/programs")));
        return new Advice("RULE", "다음 학기에 챙길 것", items, List.of(), Instant.now());
    }

    /** 포트폴리오 소개글. items 는 화면에서 고른 항목 제목·설명 */
    public PortfolioText portfolio(Long userId, String target, List<String> items) {
        List<String> clean = items == null ? List.of() : items.stream().filter(x -> x != null && !x.isBlank())
                .map(x -> x.length() > 200 ? x.substring(0, 200) : x).limit(20).toList();
        if (clean.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "PORTFOLIO_EMPTY", "포트폴리오에 넣을 항목을 먼저 골라 주세요");
        }
        String system = "너는 대학생 포트폴리오 첨삭가야. 준 항목만 근거로 써. 없는 경험을 지어내지 마. 이모지 금지, 존댓말 아닌 '~했다' 체. "
                + "JSON만 출력: {\"intro\":\"3~4문장 자기소개\",\"strengths\":[\"강점 한 줄\",\"...\"]} strengths 3개.";
        String prompt = "목표 직무: " + nz(target) + "\n항목:\n- " + String.join("\n- ", clean);
        return gemini.json(system, prompt)
                .filter(j -> !j.path("intro").asString("").isBlank())
                .map(j -> {
                    List<String> st = new ArrayList<>();
                    j.path("strengths").forEach(n -> st.add(n.asString("")));
                    return new PortfolioText("AI", j.path("intro").asString(""), st.stream().filter(x -> !x.isBlank()).limit(3).toList());
                })
                .orElseGet(() -> new PortfolioText("RULE", nz(target) + "을(를) 목표로 " + clean.size()
                        + "개의 경험을 쌓았다. " + clean.get(0) + " 등을 통해 실무 역량을 키웠다.", clean.stream().limit(3).toList()));
    }

    /** 게시글 세 줄 요약. 실패하면 null */
    public String summarizePost(String title, String content) {
        if (!gemini.enabled() || content == null || content.isBlank()) {
            return null;
        }
        String body = content.replaceAll("!\\[[^\\]]*\\]\\(/images/\\d+\\)", "").trim();
        if (body.length() > 4000) {
            body = body.substring(0, 4000);
        }
        return gemini.text("대학생 활동 기록을 세 문장 이내로 요약해. 한 일, 결과, 배운 점 순서. '~했다' 체, 이모지 금지. 요약문만 출력.",
                "제목: " + title + "\n본문:\n" + body, false).map(t -> t.length() > 400 ? t.substring(0, 400) : t).orElse(null);
    }

    private List<ProgramResponse> programsFor(StudentProfile p) {
        List<ProgramResponse> out = new ArrayList<>();
        List<String> words = new ArrayList<>();
        if (p.getDesiredCareer() != null) {
            for (String w : p.getDesiredCareer().split("\\s+")) {
                if (w.length() >= 2 && !w.matches("개발자|엔지니어|전문가")) {
                    words.add(w);
                }
            }
        }
        if (p.getInterests() != null) {
            for (String w : p.getInterests().split("[,\\s]+")) {
                if (w.length() >= 2) {
                    words.add(w);
                }
            }
        }
        for (String w : words.stream().distinct().limit(4).toList()) {
            safeList(() -> programSearch.search(w, null, null, null, null, 0, 5)).forEach(x -> {
                if (out.stream().noneMatch(o -> o.programId().equals(x.programId()))) {
                    out.add(x);
                }
            });
        }
        if (out.size() < 6) {
            safeList(() -> programSearch.search(null, null, null, null, null, 0, 10)).forEach(x -> {
                if (out.size() < 10 && out.stream().noneMatch(o -> o.programId().equals(x.programId()))) {
                    out.add(x);
                }
            });
        }
        return out.stream().limit(12).toList();
    }

    private static String nz(Object o) {
        return o == null ? "-" : String.valueOf(o);
    }

    private static <T> T safe(java.util.function.Supplier<T> s) {
        try {
            return s.get();
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static <T> List<T> safeList(java.util.function.Supplier<List<T>> s) {
        List<T> r = safe(s);
        return r == null ? List.of() : r;
    }
}
