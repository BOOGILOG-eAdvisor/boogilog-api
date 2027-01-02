package com.boogilog.api.roadmap.school;

import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * academic_units 에 빠진 학부·학과를 서버가 켜질 때 넣는다.
 * 기존 자료는 트랙·전공 단위만 있고, 트랙 위 학부(컴퓨터공학부 등)와 미래플러스대학 계약학과가 없었다.
 * 출처: 한성대 대학·학부 소개 https://www.hansung.ac.kr/hansung/6081/subview.do (2026학년도)
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AcademicUnitSeeder {

    record Row(String id, String college, String department, String name, String type) {}

    static final List<Row> ROWS = List.of(
            new Row("D01", "크리에이티브인문예술대학", "크리에이티브인문학부", "크리에이티브인문학부", "학부"),
            new Row("D02", "미래융합사회과학대학", "사회과학부", "사회과학부", "학부"),
            new Row("D03", "디자인대학", "글로벌패션산업학부", "글로벌패션산업학부", "학부"),
            new Row("D04", "디자인대학", "ICT디자인학부", "ICT디자인학부", "학부"),
            new Row("D05", "IT공과대학", "컴퓨터공학부", "컴퓨터공학부", "학부"),
            new Row("D06", "IT공과대학", "기계전자공학부", "기계전자공학부", "학부"),
            new Row("D07", "IT공과대학", "산업시스템공학부", "산업시스템공학부", "학부"),
            new Row("C01", "미래플러스대학", null, "뷰티매니지먼트학과", "학과"),
            new Row("C02", "미래플러스대학", null, "디지털콘텐츠디자인학과", "학과"),
            new Row("C03", "미래플러스대학", null, "인테리어디자인학과", "학과"),
            new Row("C04", "미래플러스대학", null, "스마트제조혁신컨설팅학과", "학과"));

    private final JdbcTemplate jdbc;

    @org.springframework.core.annotation.Order(1)
    @EventListener(ApplicationReadyEvent.class)
    public void addMissingUnits() {
        int added = 0;
        try {
            for (Row r : ROWS) {
                Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM academic_units WHERE unit_id = ?",
                        Integer.class, r.id());
                if (n != null && n == 0) {
                    jdbc.update("INSERT INTO academic_units (unit_id, college_name, department_name, unit_name, unit_type,"
                                    + " reference_year, review_status, selection_eligible) VALUES (?, ?, ?, ?, ?, 2026, ?, ?)",
                            r.id(), r.college(), r.department(), r.name(), r.type(), "verified", true);
                    added++;
                }
            }
            // 상상력교양대학은 교양 담당 조직이라 소속 학부로 고르지 않는다
            jdbc.update("UPDATE academic_units SET selection_eligible = false WHERE college_name = '상상력교양대학'");
            log.info("academic_units 에 학부·학과 {}개 추가", added);
        } catch (RuntimeException e) {
            log.warn("academic_units 에 학부·학과를 넣지 못했어요 ({}개 넣은 뒤): {}", added, e.getMessage());
        }
    }
}
