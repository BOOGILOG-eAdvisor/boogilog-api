package com.boogilog.api.roadmap.completion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/** 로드맵 블록에 연결된 이수 과목 지우기 (2번 = 대표 로드맵이 있는 선배) */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class DeleteLinkedCourseTest {

    @Autowired
    MockMvc mvc;
    @Autowired
    JdbcTemplate jdbc;

    Long completionId;
    Long blockId;
    Long roadmapId;

    @BeforeEach
    void findLinkedCourse() {
        var row = jdbc.queryForMap("SELECT b.id, b.course_completion_id, b.roadmap_id FROM roadmap_blocks b "
                + "JOIN course_completions c ON c.id = b.course_completion_id WHERE c.user_id = 2 ORDER BY b.id LIMIT 1");
        blockId = ((Number) row.get("id")).longValue();
        completionId = ((Number) row.get("course_completion_id")).longValue();
        roadmapId = ((Number) row.get("roadmap_id")).longValue();
    }

    @Test
    @DisplayName("연결을 끊고 지우고, 로드맵 블록은 남는다")
    void deletesCourseAndKeepsBlock() throws Exception {
        mvc.perform(delete("/me/course-completions/" + completionId).header("X-User-Id", 2))
                .andExpect(status().isNoContent());
        mvc.perform(get("/roadmaps/" + roadmapId).header("X-User-Id", 2)).andExpect(status().isOk());
        assertThat(count("course_completions WHERE id = " + completionId)).isZero();
        assertThat(count("roadmap_blocks WHERE id = " + blockId + " AND course_completion_id IS NULL")).isOne();
    }

    @Test
    @DisplayName("남의 이수 과목이면 못 지우고 연결도 그대로다")
    void otherUsersCourse() throws Exception {
        mvc.perform(delete("/me/course-completions/" + completionId).header("X-User-Id", 1))
                .andExpect(status().isForbidden());
        assertThat(count("roadmap_blocks WHERE course_completion_id = " + completionId)).isOne();
    }

    private Integer count(String from) {
        return jdbc.queryForObject("SELECT count(*) FROM " + from, Integer.class);
    }
}
