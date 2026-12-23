package com.boogilog.api.roadmap.fork;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import jakarta.persistence.EntityManager;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.convention.TestBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

/** 선배 추천·선배 로드맵·Fork 를 시드 학생으로 확인. 1번(25학번 웹공학·빅데이터), 2번(23학번 선배). 오늘 = 2026-12-21 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ForkApiTest {

    @Autowired
    MockMvc mvc;
    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    EntityManager em;

    @TestBean
    Clock clock;

    static Clock clock() {
        return Clock.fixed(Instant.parse("2026-12-21T03:00:00Z"), ZoneId.of("Asia/Seoul"));
    }

    /** 한 테스트가 한 트랜잭션이라, DB 를 직접 고치기 전후로 JPA 가 기억한 내용을 비운다 */
    private void sql(String sql) {
        em.flush();
        em.clear();
        jdbc.update(sql);
    }

    private ResultActions fork(long user, long roadmap, String json) throws Exception {
        return mvc.perform(post("/roadmaps/" + roadmap + "/fork").header("X-User-Id", user)
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private static long id(ResultActions actions, String path) throws Exception {
        return ((Number) JsonPath.read(actions.andReturn().getResponse().getContentAsString(), path)).longValue();
    }

    @Test
    @DisplayName("같은 트랙 선배를 진로가 비슷한 순으로 추천하고 학번·성적은 안 나온다")
    void seniors() throws Exception {
        mvc.perform(get("/seniors").param("unitId", "T038").header("X-User-Id", 1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].userId", contains(2, 3, 6)))
                .andExpect(jsonPath("$[0].match").value("SAME_CAREER"))
                .andExpect(jsonPath("$[0].career").value("백엔드 개발자"))
                .andExpect(jsonPath("$[0].tracks", contains("웹공학트랙", "빅데이터트랙")))
                .andExpect(jsonPath("$[0].canFork").value(true))
                .andExpect(jsonPath("$[0].reason").value("웹공학트랙·빅데이터트랙이 같고 희망 진로(백엔드 개발자)도 같아요"))
                .andExpect(jsonPath("$[0].displayName").value("서버 짓는 선배"))
                .andExpect(jsonPath("$[0].roadmapId").value(2))
                .andExpect(content().string(Matchers.not(Matchers.containsString("DEMO2023"))));
        mvc.perform(get("/seniors").param("unitId", "T038").param("career", "프론트엔드").header("X-User-Id", 1))
                .andExpect(jsonPath("$[0].userId").value(3))
                .andExpect(jsonPath("$[?(@.match!='SAME_TRACK')]", hasSize(1)));
        mvc.perform(get("/seniors").param("limit", "1").header("X-User-Id", 1)).andExpect(jsonPath("$", hasSize(1)));
        mvc.perform(get("/seniors").param("limit", "많이")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
        mvc.perform(get("/seniors").param("unitId", "NOPE")).andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("미니홈피만 공개한 선배는 추천에만 나오고 로드맵은 숨긴다. 비공개면 추천에도 안 나온다")
    void privacy() throws Exception {
        sql("update user_privacy_settings set visibility = 'HOMEPAGE' where user_id = 2");
        mvc.perform(get("/seniors").param("unitId", "T036").header("X-User-Id", 1))
                .andExpect(jsonPath("$[*].userId", contains(2)))
                .andExpect(jsonPath("$[0].canFork").value(false))
                .andExpect(jsonPath("$[0].roadmapId").value(nullValue()))
                .andExpect(jsonPath("$[0].roadmapTitle").value(nullValue()));
        mvc.perform(get("/users/2/roadmap").header("X-User-Id", 1)).andExpect(status().isForbidden());
        fork(1, 2, "{}").andExpect(status().isForbidden());
        // 저장한 설정이 아예 없으면 비공개
        sql("delete from user_privacy_settings where user_id = 3");
        fork(1, 3, "{}").andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("FORBIDDEN"));
        mvc.perform(get("/seniors").param("unitId", "T038").header("X-User-Id", 1))
                .andExpect(jsonPath("$[*].userId", contains(2, 6)));
    }

    @Test
    @DisplayName("이수 내역·포인트를 비공개로 한 선배는 상태와 포인트를 가린다. 개인 메모는 늘 뺀다")
    void hidesPrivateParts() throws Exception {
        mvc.perform(get("/users/2/roadmap").header("X-User-Id", 1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.semesters", hasSize(8)))
                .andExpect(jsonPath("$.semesters[0].blocks[0].status").value("COMPLETED"))
                .andExpect(jsonPath("$..note", everyItem(nullValue())));
        sql("update user_privacy_settings set show_course_completions = false, show_program_points = false "
                + "where user_id = 6");
        mvc.perform(get("/users/6/roadmap").header("X-User-Id", 1))
                .andExpect(jsonPath("$..status", everyItem(nullValue())))
                .andExpect(jsonPath("$..points", everyItem(nullValue())));
    }

    @Test
    @DisplayName("Fork 하면 내 트랙에 맞게 바뀌고, 검사에 오류·경고가 없고, 비교 화면에서 원본과 같이 볼 수 있다")
    void forkAndCompare() throws Exception {
        sql("delete from course_offerings where course_code = 'V020012' and academic_year = 2026");
        ResultActions made = fork(1, 3, "{\"title\": \"UX 선배 Fork\", \"fromYear\": 3}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.sourceRoadmapId").value(3))
                .andExpect(jsonPath("$.changes[?(@.type=='REMOVE')].before.title", hasItem("UXUI 디자인스튜디오1")))
                .andExpect(jsonPath("$.changes[?(@.type=='ADD')].after.courseCode", hasItem("V022003")))
                .andExpect(jsonPath("$.changes[?(@.type=='ADD')].typeLabel", hasItem("추가")))
                .andExpect(jsonPath("$.changes[?(@.type=='KEEP')].reason", everyItem(Matchers.not(Matchers.emptyString()))))
                .andExpect(jsonPath("$.changes[?(@.type=='EMPTY')].before.title", hasItem("데이터베이스")));
        long forkId = id(made, "$.forkId");
        long roadmapId = id(made, "$.roadmapId");
        mvc.perform(get("/roadmaps/" + roadmapId + "/check").header("X-User-Id", 1))
                .andExpect(jsonPath("$.errorCount").value(0))
                .andExpect(jsonPath("$.warningCount").value(0));

        // 선배가 나중에 비공개로 바꾸거나 로드맵을 지워도 Fork 한 때의 원본은 남는다
        mvc.perform(delete("/roadmaps/3").header("X-User-Id", 3)).andExpect(status().isNoContent());
        mvc.perform(get("/forks/" + forkId).header("X-User-Id", 1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.source.displayName").value("화면 그리는 선배"))
                .andExpect(jsonPath("$.source.semesters", hasSize(8)))
                .andExpect(jsonPath("$.mine.title").value("UX 선배 Fork"))
                .andExpect(jsonPath("$.changes[?(@.type=='EMPTY')].reason",
                        hasItem("2026년 개설 기록이 없는 과목이라 비워 뒀어요")));
        mvc.perform(get("/forks/" + forkId).header("X-User-Id", 7)).andExpect(status().isForbidden());

        mvc.perform(delete("/roadmaps/" + roadmapId).header("X-User-Id", 1)).andExpect(status().isNoContent());
        mvc.perform(get("/forks/" + forkId).header("X-User-Id", 1)).andExpect(status().isNotFound());
        em.flush();
        assertThat(jdbc.queryForObject("select count(*) from fork_changes where fork_id = " + forkId, Long.class))
                .isZero();
    }

    @Test
    @DisplayName("내 로드맵·없는 로드맵·대표가 아닌 로드맵은 Fork 못 하고, 이름을 비우면 선배 이름으로 만든다")
    void rejects() throws Exception {
        fork(2, 2, "{}").andExpect(status().isBadRequest());
        fork(1, 99999, "{}").andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ROADMAP_NOT_FOUND"));
        long id = id(fork(1, 2, "{}").andExpect(status().isCreated()), "$.roadmapId");
        mvc.perform(get("/roadmaps/" + id).header("X-User-Id", 1))
                .andExpect(jsonPath("$.title").value("서버 짓는 선배 로드맵 Fork"))
                .andExpect(jsonPath("$.isPrimary").value(true));
        sql("update roadmaps set is_primary = false where id = 2");
        fork(1, 2, "{}").andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("트랙 추천 결과에 그 트랙 선배가 같이 나온다")
    void recommendationIncludesSeniors() throws Exception {
        mvc.perform(post("/recommendations/tracks").header("X-User-Id", 7).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"careerCategory\": \"게임·그래픽\", \"interests\": [\"게임\", \"그림\"]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.seniors[?(@.unitId=='T030')].userId", contains(13)));
    }

    @Test
    @DisplayName("데이터베이스 2026년 1학기 개설 이력 확인")
    void databaseOfferingVerified() throws Exception {
        assertThat(jdbc.queryForObject(
                "select count(*) from course_offerings where course_code = 'V020012' and academic_year = 2026 and semester = 1",
                Long.class)).isEqualTo(1L);

        ResultActions made = fork(1, 3, "{\"fromYear\": 3}")
                .andExpect(status().isCreated());

        long roadmapId = id(made, "$.roadmapId");

        mvc.perform(get("/roadmaps/" + roadmapId).header("X-User-Id", 1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.semesters[*].blocks[*].courseCode", hasItem("V020012")));
    }
}
