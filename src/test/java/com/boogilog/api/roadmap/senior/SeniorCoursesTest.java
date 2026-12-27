package com.boogilog.api.roadmap.senior;

import static org.assertj.core.api.Assertions.assertThat;

import com.boogilog.api.roadmap.senior.SeniorCourses.Taken;
import com.boogilog.api.roadmap.student.StudentProfile;
import com.boogilog.api.roadmap.student.StudentProfileRepository;
import jakarta.persistence.EntityManager;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

/** 시드의 웹공학 선배 2·3번(2023 입학), 6번(2024 입학)으로 센다. 1번은 2025 입학, 7번은 2026 입학 */
@SpringBootTest
@Transactional
class SeniorCoursesTest {

    @Autowired
    SeniorCourses seniorCourses;
    @Autowired
    StudentProfileRepository profiles;
    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    EntityManager em;

    private Map<String, Taken> web(long userId) {
        em.clear(); // jdbc 로 바꾼 값을 다시 읽도록
        StudentProfile me = profiles.findById(userId).orElseThrow();
        return seniorCourses.load(me, List.of("T038", "T036")).getOrDefault("T038", Map.of());
    }

    @Test
    @DisplayName("같은 트랙 선배만 세고, 한 명만 들은 과목은 뺀다")
    void countsSameTrackSeniors() {
        assertThat(web(1).get("V020012")).isEqualTo(new Taken(3, 3, 3));
        // 희망 진로를 안 적은 7번은 비슷한 선배가 없다. 이수 내역을 비공개로 둔 1번은 7번의 선배지만 안 센다
        assertThat(web(7).get("V020012")).isEqualTo(new Taken(3, 0, 3));
        assertThat(web(7).get("V020001")).isEqualTo(new Taken(3, 0, 3));
        // 빅데이터트랙 선배는 2번 한 명뿐이라 아무 과목도 안 센다
        assertThat(seniorCourses.load(profiles.findById(1L).orElseThrow(), List.of("T036")).get("T036")).isEmpty();
        // 6번에게 선배는 2·3번뿐 (후배 1번은 안 셈)
        assertThat(web(6).get("V020001").total()).isEqualTo(2);
    }

    @Test
    @DisplayName("비공개이거나 이수 내역을 숨긴 선배, F 받은 기록은 세지 않는다")
    void respectsPrivacyAndSkipsFailed() {
        jdbc.update("update user_privacy_settings set show_course_completions = false where user_id = 2");
        assertThat(web(1).get("V020012").total()).isEqualTo(2);
        jdbc.update("update course_completions set grade_value = 'F' where user_id = 3 and course_code = 'V020012'");
        assertThat(web(1)).doesNotContainKey("V020012");
        jdbc.update("update user_privacy_settings set visibility = 'PRIVATE' where user_id in (3, 6)");
        assertThat(web(1)).isEmpty();
    }
}
