package com.boogilog.api.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.convention.TestBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/** 관리자 대시보드. 900번 = 관리자(role ADMIN), 1번 = 학생. 오늘 = 2026-12-29 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AdminApiTest {

    static final long ADMIN = 900;

    @Autowired
    MockMvc mvc;
    @Autowired
    JdbcTemplate jdbc;

    @TestBean
    Clock clock;

    static Clock clock() {
        return Clock.fixed(Instant.parse("2026-12-29T03:00:00Z"), ZoneId.of("Asia/Seoul"));
    }

    @BeforeEach
    void admin() {
        jdbc.update("INSERT INTO users (id, email, password_hash, display_name, role, synthetic, created_at, updated_at) "
                + "VALUES (900, 'admin-test@example.com', 'x', '관리자', 'ADMIN', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)");
    }

    @Test
    @DisplayName("학생은 관리자 화면을 못 본다")
    void studentForbidden() throws Exception {
        mvc.perform(get("/admin/stats").header("X-User-Id", 1)).andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("ADMIN_EMAILS 에 있는 이메일도 관리자")
    void adminByEmail() throws Exception {
        jdbc.update("UPDATE users SET email = 'admin@example.com' WHERE id = 7");
        mvc.perform(get("/admin/stats").header("X-User-Id", 7)).andExpect(status().isOk());
    }

    @Test
    @DisplayName("전체 기간 KPI: 시드 학생 수, 로드맵 작성 학생, 관리자는 학생 수에서 빠진다")
    void kpis() throws Exception {
        long students = jdbc.queryForObject("SELECT COUNT(*) FROM users WHERE role = 'STUDENT'", Long.class);
        long roadmapUsers = jdbc.queryForObject("SELECT COUNT(DISTINCT user_id) FROM roadmaps", Long.class);
        mvc.perform(get("/admin/stats").param("range", "ALL").header("X-User-Id", ADMIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.range").value("ALL"))
                .andExpect(jsonPath("$.since").doesNotExist())
                .andExpect(jsonPath("$.kpis.totalStudents").value(students))
                .andExpect(jsonPath("$.kpis.roadmapStudents").value(roadmapUsers))
                .andExpect(jsonPath("$.kpis.forksPrevious").doesNotExist());
    }

    @Test
    @DisplayName("이번 학기 = 9월 1일부터, 1·2월도 2학기")
    void semesterStart() throws Exception {
        assertThat(AdminRange.SEMESTER.since(LocalDate.of(2027, 1, 10))).isEqualTo(LocalDate.of(2026, 9, 1));
        assertThat(AdminRange.SEMESTER.since(LocalDate.of(2027, 4, 1))).isEqualTo(LocalDate.of(2027, 3, 1));
        assertThat(AdminRange.SEMESTER.previousSince(LocalDate.of(2026, 12, 29))).isEqualTo(LocalDate.of(2026, 3, 1));
        mvc.perform(get("/admin/stats").header("X-User-Id", ADMIN))
                .andExpect(jsonPath("$.since").value("2026-09-01"));
    }

    @Test
    @DisplayName("트랙 조합: 실제 선택은 student_tracks, 둘러본 수는 TRACK_COMBO_VIEW 기록 (A×B 와 B×A 는 같은 조합)")
    void combos() throws Exception {
        mvc.perform(post("/me/activity").header("X-User-Id", 1).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"eventType\":\"TRACK_COMBO_VIEW\",\"entityType\":\"combo\",\"entityId\":\"T036+T038\"}"))
                .andExpect(status().isNoContent());
        mvc.perform(post("/me/activity").header("X-User-Id", 7).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"eventType\":\"TRACK_COMBO_VIEW\",\"entityId\":\"T038+T036\"}"))
                .andExpect(status().isNoContent());
        mvc.perform(get("/admin/stats").param("range", "ALL").header("X-User-Id", ADMIN))
                .andExpect(jsonPath("$.combos[0].track1Id").value("T038"))
                .andExpect(jsonPath("$.combos[0].track2Id").value("T036"))
                .andExpect(jsonPath("$.combos[0].viewed").value(2))
                .andExpect(jsonPath("$.combos[0].chosen").value(
                        jdbc.queryForObject("SELECT COUNT(*) FROM student_tracks a JOIN student_tracks b ON a.user_id = b.user_id "
                                + "AND a.track_slot = 1 AND b.track_slot = 2 WHERE a.academic_unit_id = 'T038' AND b.academic_unit_id = 'T036'", Long.class)));
    }

    @Test
    @DisplayName("모르는 eventType 은 기록 안 함")
    void badActivity() throws Exception {
        mvc.perform(post("/me/activity").header("X-User-Id", 1).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"eventType\":\"DROP_TABLE\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("많이 넣은 과목과 추천 로드맵 후보가 나오고, 표시를 붙이고 뗄 수 있다")
    void roadmapsAndBadge() throws Exception {
        mvc.perform(get("/admin/stats").param("range", "ALL").header("X-User-Id", ADMIN))
                .andExpect(jsonPath("$.topCourses[0].rank").value(1))
                .andExpect(jsonPath("$.roadmaps[*].userId", hasItem(2)))
                .andExpect(jsonPath("$.roadmaps[0].badge").value("NONE"));
        Long roadmapId = jdbc.queryForObject("SELECT MIN(id) FROM roadmaps WHERE user_id = 2 AND is_primary = TRUE", Long.class);

        mvc.perform(put("/admin/roadmaps/" + roadmapId + "/badge").header("X-User-Id", ADMIN)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"badge\":\"ALUMNI\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.badge").value("ALUMNI"));
        mvc.perform(get("/admin/stats").param("range", "ALL").header("X-User-Id", ADMIN))
                .andExpect(jsonPath("$.roadmaps[?(@.roadmapId == " + roadmapId + ")].badge", hasItem("ALUMNI")));

        mvc.perform(put("/admin/roadmaps/" + roadmapId + "/badge").header("X-User-Id", ADMIN)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"badge\":\"NONE\"}"))
                .andExpect(status().isOk());
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM roadmap_badges WHERE roadmap_id = ?", Long.class, roadmapId)).isZero();

        mvc.perform(put("/admin/roadmaps/" + roadmapId + "/badge").header("X-User-Id", 1)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"badge\":\"ALUMNI\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("CSV 내보내기")
    void csv() throws Exception {
        mvc.perform(get("/admin/stats.csv").param("range", "ALL").header("X-User-Id", ADMIN))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", containsString("boogilog-admin-all.csv")))
                .andExpect(content().string(containsString("KPI,가입 학생")));
    }
}
