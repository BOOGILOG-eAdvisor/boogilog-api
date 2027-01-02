package com.boogilog.api.roadmap.school;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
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
 * 2024~2025학년도 강의시간표에만 있고 지금 자료(2026)에는 없는 과목 (예: 작업경영 CTE0023).
 * 23·24학번이 예전에 들은 과목을 이수 입력할 수 있게 course_catalog 에 넣는다.
 * 출처: 2024-1·2, 2025-1·2 강의시간표 (past_courses_2024_2025.csv)
 */
@Slf4j
@Component
public class PastCourseCatalog {

    public record Course(String code, String name, BigDecimal credits, String category, List<String> terms) {}

    private final JdbcTemplate jdbc;
    private final Map<String, Course> courses = new HashMap<>();

    public PastCourseCatalog(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
        try (BufferedReader r = new BufferedReader(new InputStreamReader(
                new ClassPathResource("past_courses_2024_2025.csv").getInputStream(), StandardCharsets.UTF_8))) {
            r.readLine();
            for (String line; (line = r.readLine()) != null; ) {
                List<String> f = csv(line);
                if (f.size() < 5 || f.get(0).isBlank()) {
                    continue;
                }
                courses.put(f.get(0), new Course(f.get(0), f.get(1),
                        f.get(2).isBlank() ? null : BigDecimal.valueOf(Double.parseDouble(f.get(2))),
                        f.get(3).isBlank() ? null : f.get(3), List.of(f.get(4).split("/"))));
            }
        } catch (Exception e) {
            log.warn("예전 과목 목록을 못 읽었어요: {}", e.getMessage());
        }
        log.info("2024~2025 과목 {}개 읽음", courses.size());
    }

    public Optional<Course> find(String code) {
        return code == null ? Optional.empty() : Optional.ofNullable(courses.get(code.trim().toUpperCase()));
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
            log.info("course_catalog 에 2024~2025 과목 {}개 추가", added);
        } catch (RuntimeException e) {
            log.warn("2024~2025 과목을 course_catalog 에 넣지 못했어요 ({}개 넣은 뒤): {}", added, e.getMessage());
        }
    }

    /** 따옴표 안 쉼표를 지키는 CSV 한 줄 나누기 */
    static List<String> csv(String line) {
        List<String> out = new java.util.ArrayList<>();
        StringBuilder sb = new StringBuilder();
        boolean q = false;
        for (int i = 0; i < line.length(); i++) {
            char ch = line.charAt(i);
            if (ch == '"') {
                if (q && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    sb.append('"');
                    i++;
                } else {
                    q = !q;
                }
            } else if (ch == ',' && !q) {
                out.add(sb.toString());
                sb.setLength(0);
            } else {
                sb.append(ch);
            }
        }
        out.add(sb.toString());
        return out;
    }
}
