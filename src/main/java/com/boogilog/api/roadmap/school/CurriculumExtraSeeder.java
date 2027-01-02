package com.boogilog.api.roadmap.school;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * 교육과정이 비어 있던 트랙·학과의 교육과정을 넣는다 (curriculum_extra_2026.csv).
 * 출처: 각 학부 홈페이지 교육과정소개 페이지, 없는 곳은 2024~2025 강의시간표의 트랙별 개설 과목(강의시간표 추정).
 * 이미 교육과정이 있는 트랙은 건드리지 않는다.
 */
@Slf4j
@Component
public class CurriculumExtraSeeder {

    private static final int ROW_BASE = 900_000;

    private final JdbcTemplate jdbc;

    private final boolean enabled;

    public CurriculumExtraSeeder(JdbcTemplate jdbc,
                                 @org.springframework.beans.factory.annotation.Value("${boogilog.seed.curriculum-extra:true}") boolean enabled) {
        this.jdbc = jdbc;
        this.enabled = enabled;
    }

    @Order(2)
    @EventListener(ApplicationReadyEvent.class)
    public void addMissingCurricula() {
        if (!enabled) {
            return; // 자동 테스트는 원래 시드(일부 트랙만 교육과정)로 엔진 동작을 본다
        }
        int added = 0;
        try {
            List<List<String>> rows = read();
            Set<String> filled = new HashSet<>(jdbc.queryForList(
                    "SELECT DISTINCT academic_unit_id FROM curriculum_courses WHERE academic_unit_id IS NOT NULL "
                            + "AND source_row < " + ROW_BASE, String.class));
            Set<String> units = new HashSet<>(jdbc.queryForList("SELECT unit_id FROM academic_units", String.class));
            for (int i = 0; i < rows.size(); i++) {
                List<String> r = rows.get(i);
                String unit = r.get(0);
                String code = r.get(4);
                if (filled.contains(unit) || !units.contains(unit)) {
                    continue;
                }
                int sourceRow = ROW_BASE + i + 1;
                Integer exists = jdbc.queryForObject("SELECT COUNT(*) FROM curriculum_courses WHERE source_row = ?",
                        Integer.class, sourceRow);
                if (exists != null && exists > 0) {
                    continue;
                }
                Integer inCatalog = jdbc.queryForObject("SELECT COUNT(*) FROM course_catalog WHERE course_code = ?",
                        Integer.class, code);
                if (inCatalog != null && inCatalog == 0) {
                    jdbc.update("INSERT INTO course_catalog (course_code, course_name, name_status) VALUES (?, ?, ?)",
                            code, r.get(5), "verified");
                }
                String unitName = jdbc.queryForObject("SELECT unit_name FROM academic_units WHERE unit_id = ?",
                        String.class, unit);
                jdbc.update("INSERT INTO curriculum_courses (source_row, source_unit_name, academic_unit_id, "
                                + "recommended_year, recommended_semester, completion_category, reported_course_code, "
                                + "catalog_course_code, reported_course_name, credits, source_type, curriculum_year_note, "
                                + "source_url, review_status) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                        sourceRow, unitName, unit, Integer.parseInt(r.get(1)), Integer.parseInt(r.get(2)), r.get(3),
                        code, code, r.get(5), new java.math.BigDecimal(r.get(6)), r.get(7), "2026 기준 (부기로그 보강)",
                        r.get(8).isBlank() ? null : r.get(8), r.get(9));
                added++;
            }
            log.info("curriculum_courses 에 보강 교육과정 {}행 추가", added);
        } catch (RuntimeException e) {
            log.warn("보강 교육과정을 넣지 못했어요 ({}행 넣은 뒤): {}", added, e.getMessage());
        }
    }

    private static List<List<String>> read() {
        List<List<String>> out = new ArrayList<>();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(
                new ClassPathResource("curriculum_extra_2026.csv").getInputStream(), StandardCharsets.UTF_8))) {
            r.readLine();
            for (String line; (line = r.readLine()) != null; ) {
                List<String> f = PastCourseCatalog.csv(line);
                if (f.size() >= 10) {
                    out.add(f);
                }
            }
        } catch (Exception e) {
            throw new IllegalStateException("curriculum_extra_2026.csv 를 못 읽었어요: " + e.getMessage(), e);
        }
        return out;
    }
}
