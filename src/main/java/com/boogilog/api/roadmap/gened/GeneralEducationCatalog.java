package com.boogilog.api.roadmap.gened;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * 한성대 교양과목 319개 (resources/gened/courses.csv) 와 구과목 인정표 (substitutions.csv).
 * 출처·한계는 resources/gened/README.md. 영역이 확인 안 된 과목은 area=null 로 두고 임의로 정하지 않는다.
 *
 * 서버가 다 켜진 뒤(ApplicationReadyEvent) course_catalog 에 없는 교양 과목코드를 넣는다.
 * 로드맵 블록·이수 기록이 course_catalog 를 외래키로 보기 때문. 기존 전공 과목은 건드리지 않는다.
 */
@Slf4j
@Component
public class GeneralEducationCatalog {

    /** 선필교 영역 코드 → 이름 */
    public static final Map<String, String> AREAS = Collections.unmodifiableMap(new LinkedHashMap<>(Map.of(
            "HUMANITIES", "인문학적 상상력",
            "SOCIAL", "사회과학적 상상력",
            "NATURAL", "과학기술 상상력",
            "ART", "예술과 스포츠 상상력",
            "CONVERGENCE", "융합적 상상력")));

    /** 화면에 보일 순서 */
    public static final List<String> AREA_ORDER = List.of("HUMANITIES", "SOCIAL", "NATURAL", "ART", "CONVERGENCE");

    /**
     * @param category 교필 / 선필교 / 일교 / 일선 / 구교필
     * @param area     선필교 영역 코드. 확인된 영역만 (autoAreaEligible=true). 아니면 null
     * @param areaCandidate 확인 전 후보 영역 (표시용)
     * @param recommendable 앞으로 추천해도 되는 과목 (현재 공개 교육과정표에 있음)
     */
    public record Course(String code, String name, double credits, String category, String area,
                         String areaCandidate, String verification, boolean recommendable, String note) {

        public boolean distribution() {
            return "선필교".equals(category);
        }
    }

    /** 19~23학번 구과목 → 선필교 영역 인정 (2024-1 이전 이수분) */
    public record LegacyArea(String code, String name, double credits, String area, boolean automatic) {
    }

    private final JdbcTemplate jdbc;
    private final Map<String, Course> courses;
    private final Map<String, LegacyArea> legacy;

    public GeneralEducationCatalog(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
        this.courses = loadCourses();
        this.legacy = loadLegacy();
        log.info("교양과목 {}개, 구과목 인정 {}개 읽음", courses.size(), legacy.size());
    }

    public Optional<Course> find(String code) {
        return code == null ? Optional.empty() : Optional.ofNullable(courses.get(code.trim().toUpperCase()));
    }

    public Collection<Course> all() {
        return courses.values();
    }

    public Optional<LegacyArea> legacyArea(String code) {
        return code == null ? Optional.empty() : Optional.ofNullable(legacy.get(code.trim().toUpperCase()));
    }

    public static String areaName(String code) {
        return code == null ? null : AREAS.get(code);
    }

    @EventListener(ApplicationReadyEvent.class)
    public void addMissingToCatalog() {
        int added = 0;
        try {
            for (Course c : courses.values()) {
                Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM course_catalog WHERE course_code = ?",
                        Integer.class, c.code());
                if (n != null && n == 0) {
                    jdbc.update("INSERT INTO course_catalog (course_code, course_name, name_status) VALUES (?, ?, ?)",
                            c.code(), c.name(), "verified");
                    added++;
                }
            }
            log.info("course_catalog 에 교양과목 {}개 추가", added);
        } catch (RuntimeException e) {
            log.warn("교양과목을 course_catalog 에 넣지 못했어요 ({}개 넣은 뒤): {}", added, e.getMessage());
        }
    }

    // ───────────────────────── CSV ─────────────────────────

    private static Map<String, Course> loadCourses() {
        Map<String, Course> map = new LinkedHashMap<>();
        for (Map<String, String> r : readCsv("gened/courses.csv")) {
            String code = r.get("courseCode").trim().toUpperCase();
            if (code.isEmpty()) {
                continue;
            }
            String area = blankToNull(r.get("areaCode"));
            boolean auto = "true".equalsIgnoreCase(r.get("autoAreaEligible"));
            map.put(code, new Course(code, r.get("courseName").trim(), parse(r.get("credits")), r.get("category").trim(),
                    auto && AREAS.containsKey(area) ? area : null, area, r.get("verification"),
                    "true".equalsIgnoreCase(r.get("futureRecommendationCandidate")), blankToNull(r.get("note"))));
        }
        return map;
    }

    private static Map<String, LegacyArea> loadLegacy() {
        Map<String, LegacyArea> map = new LinkedHashMap<>();
        for (Map<String, String> r : readCsv("gened/substitutions.csv")) {
            if (!"LEGACY_AREA_CREDIT".equals(r.get("ruleType"))) {
                continue;
            }
            String area = blankToNull(r.get("targetAreaCode"));
            if (area == null || !AREAS.containsKey(area)) {
                continue;
            }
            String code = r.get("oldCourseCode").trim().toUpperCase();
            map.put(code, new LegacyArea(code, r.get("oldCourseName"), parse(r.get("oldCredits")), area,
                    "true".equalsIgnoreCase(r.get("automaticEligible"))));
        }
        return map;
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    private static double parse(String s) {
        try {
            return s == null || s.isBlank() ? 0 : Double.parseDouble(s.trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /** 따옴표 안 쉼표·줄바꿈을 처리하는 간단한 CSV 읽기 (UTF-8 BOM 허용) */
    static List<Map<String, String>> readCsv(String path) {
        try (InputStream in = new ClassPathResource(path).getInputStream();
             BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            StringBuilder all = new StringBuilder();
            char[] buf = new char[8192];
            int n;
            while ((n = reader.read(buf)) > 0) {
                all.append(buf, 0, n);
            }
            String text = all.length() > 0 && all.charAt(0) == '\uFEFF' ? all.substring(1) : all.toString();
            List<List<String>> rows = parseRows(text);
            if (rows.isEmpty()) {
                return List.of();
            }
            List<String> header = rows.get(0);
            List<Map<String, String>> out = new ArrayList<>();
            for (List<String> row : rows.subList(1, rows.size())) {
                if (row.size() == 1 && row.get(0).isBlank()) {
                    continue;
                }
                Map<String, String> m = new LinkedHashMap<>();
                for (int i = 0; i < header.size(); i++) {
                    m.put(header.get(i).trim(), i < row.size() ? row.get(i) : "");
                }
                out.add(m);
            }
            return out;
        } catch (IOException e) {
            throw new IllegalStateException("교양 데이터 파일을 읽지 못했어요: " + path, e);
        }
    }

    private static List<List<String>> parseRows(String text) {
        List<List<String>> rows = new ArrayList<>();
        List<String> row = new ArrayList<>();
        StringBuilder cell = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            if (quoted) {
                if (ch == '"') {
                    if (i + 1 < text.length() && text.charAt(i + 1) == '"') {
                        cell.append('"');
                        i++;
                    } else {
                        quoted = false;
                    }
                } else {
                    cell.append(ch);
                }
            } else if (ch == '"') {
                quoted = true;
            } else if (ch == ',') {
                row.add(cell.toString());
                cell.setLength(0);
            } else if (ch == '\n' || ch == '\r') {
                if (ch == '\r' && i + 1 < text.length() && text.charAt(i + 1) == '\n') {
                    i++;
                }
                row.add(cell.toString());
                cell.setLength(0);
                rows.add(row);
                row = new ArrayList<>();
            } else {
                cell.append(ch);
            }
        }
        if (cell.length() > 0 || !row.isEmpty()) {
            row.add(cell.toString());
            rows.add(row);
        }
        return rows;
    }
}
