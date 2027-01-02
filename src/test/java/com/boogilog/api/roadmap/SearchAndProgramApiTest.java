package com.boogilog.api.roadmap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

/** 과목 검색, 비교과 검색, 내 비교과 기록 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class SearchAndProgramApiTest {

    @Autowired
    MockMvc mvc;
    @Autowired
    JdbcTemplate jdbc;

    @Test
    @DisplayName("과목 검색: 띄어쓰기를 무시하고, 트랙마다 이수구분이 다르면 category는 비운다")
    void searchCourses() throws Exception {
        mvc.perform(get("/courses").param("keyword", " 웹 프로그래밍"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].name", hasItem("웹 프로그래밍")))
                .andExpect(jsonPath("$[?(@.courseCode=='V024003')].category").value(hasItem(nullValue())))
                .andExpect(jsonPath("$[?(@.courseCode=='V024003')].credits").value(3.0))
                .andExpect(jsonPath("$[?(@.courseCode=='V024003')].tracks[?(@.unitId=='T038')].category").value("전필"))
                .andExpect(jsonPath("$[?(@.courseCode=='V024003')].tracks[?(@.unitId=='T036')].category").value("전선"));
        mvc.perform(get("/courses").param("keyword", "v024003"))
                .andExpect(jsonPath("$", hasSize(1)));
        mvc.perform(get("/courses").param("keyword", "없는과목이름"))
                .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    @DisplayName("2024~2025 강의시간표에만 있는 과목(작업경영)도 검색된다")
    void searchPastCourses() throws Exception {
        mvc.perform(get("/courses").param("keyword", "작업경영"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.courseCode=='CTE0023')].credits").value(3.0))
                .andExpect(jsonPath("$[?(@.courseCode=='CTE0023')].category").value("전기"));
    }

    @Test
    @DisplayName("교양도 검색되고, 학점은 교양 데이터에서 채운다")
    void searchGeneralCourses() throws Exception {
        mvc.perform(get("/courses").param("keyword", "GEN0912"))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].name").value("퍼실리테이팅과 자기개발"))
                .andExpect(jsonPath("$[0].category").value("교양"))
                .andExpect(jsonPath("$[0].credits").value(3))
                .andExpect(jsonPath("$[0].tracks", hasSize(0)));
        mvc.perform(get("/courses").param("keyword", "GEN1036"))
                .andExpect(jsonPath("$[0].category").value(nullValue()));
    }

    @Test
    @DisplayName("학기로 거르면 그 학기에 열린 과목만, 페이지는 겹치지 않는다")
    void searchBySemesterAndPage() throws Exception {
        mvc.perform(get("/courses").param("semester", "2026-2").param("size", "100"))
                .andExpect(jsonPath("$", hasSize(100)))
                .andExpect(jsonPath("$[*].offeredSemesters", everyItem(hasItem("2026-2"))));
        mvc.perform(get("/courses").param("semester", "2030-1")).andExpect(jsonPath("$", hasSize(0)));
        String first = mvc.perform(get("/courses")).andExpect(jsonPath("$", hasSize(20)))
                .andReturn().getResponse().getContentAsString();
        String second = mvc.perform(get("/courses").param("page", "1")).andExpect(jsonPath("$", hasSize(20)))
                .andReturn().getResponse().getContentAsString();
        java.util.List<String> a = com.jayway.jsonpath.JsonPath.read(first, "$[*].courseCode");
        java.util.List<String> b = com.jayway.jsonpath.JsonPath.read(second, "$[*].courseCode");
        assertThat(a).doesNotContainAnyElementsOf(b);
    }

    @Test
    @DisplayName("이름이 빈 과목은 교육과정 이름으로 찾고, 어디에도 이름이 없으면 뺀다 (MySQL 자료 모양)")
    void courseWithoutCatalogName() throws Exception {
        jdbc.update("UPDATE course_catalog SET course_name = NULL WHERE course_code IN ('R016014', 'GEN0912')");
        mvc.perform(get("/courses").param("keyword", "행정법"))
                .andExpect(jsonPath("$[?(@.courseCode=='R016014')].name").value("공공관리자를 위한 행정법Ⅰ"));
        mvc.perform(get("/courses").param("keyword", "GEN0912")).andExpect(jsonPath("$", hasSize(0)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/courses?semester=2026", "/courses?semester=2026-3", "/courses?page=-1",
            "/courses?size=0", "/programs?size=101", "/programs?page=abc", "/programs?mode=ZOOM",
            "/programs?minPoints=-1", "/programs?maxPoints=-1", "/programs?minPoints=30&maxPoints=10",
            "/programs?minPoints=abc"})
    @DisplayName("잘못된 검색 조건은 400")
    void invalidSearch(String url) throws Exception {
        mvc.perform(get(url)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
    }

    @Test
    @DisplayName("비교과 검색: 이름, 지원영역, 활동형태")
    void searchPrograms() throws Exception {
        mvc.perform(get("/programs").param("keyword", "한성튜터링"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].programId").value("EX0002"))
                .andExpect(jsonPath("$[0].minPoints").value(30))
                .andExpect(jsonPath("$[0].maxPoints").value(30));
        mvc.perform(get("/programs").param("category", "창업역량강화"))
                .andExpect(jsonPath("$", hasSize(9)))
                .andExpect(jsonPath("$[*].category", everyItem(is("창업역량강화"))));
        mvc.perform(get("/programs").param("category", "공모전·대회").param("size", "100"))
                .andExpect(jsonPath("$", hasSize(38)));
        mvc.perform(get("/programs").param("keyword", "EX없음")).andExpect(jsonPath("$", hasSize(0)));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM extracurricular_programs", Integer.class)).isEqualTo(355);
    }

    @Test
    @DisplayName("비교과 거르기: 포인트는 시안 버튼(5P, 10~30P, 40P 이상)대로, 범위는 가장 적은 포인트로 본다")
    void filterProgramsByPoints() throws Exception {
        assertThat(programIds("minPoints=5&maxPoints=5")).hasSize(51).contains("EX0001");  // 5~40
        assertThat(programIds("minPoints=10&maxPoints=30")).hasSize(100).contains("EX0011").doesNotContain("EX0001");
        assertThat(programIds("minPoints=10&maxPoints=30&page=2")).hasSize(36);
        assertThat(programIds("minPoints=40")).hasSize(65).contains("EX0005").doesNotContain("EX0001", "EX0011");
        assertThat(programIds("maxPoints=4")).hasSize(1);
    }

    @Test
    @DisplayName("비교과 거르기: 방식. 확인 안 된 비교과는 null 이고 방식으로 거르면 빠진다")
    void filterProgramsByMode() throws Exception {
        assertThat(programIds("mode=ONLINE")).hasSize(10).contains("EX0017", "EX0050");
        assertThat(programIds("mode=OFFLINE")).containsExactly("EX0152", "EX0175", "EX0187", "EX0188");
        assertThat(programIds("mode=MIXED")).containsExactly("EX0140");
        mvc.perform(get("/programs?mode=MIXED")).andExpect(jsonPath("$[0].deliveryMode").value("MIXED"));
        mvc.perform(get("/programs?keyword=한성튜터링")).andExpect(jsonPath("$[0].deliveryMode").value(nullValue()));
    }

    @Test
    @DisplayName("비교과 거르기: 조건을 같이 쓰면 모두 맞는 것만, 거른 뒤에 페이지를 나눈다")
    void filterProgramsTogether() throws Exception {
        assertThat(programIds("mode=OFFLINE&minPoints=40")).containsExactly("EX0187", "EX0188");
        assertThat(programIds("mode=OFFLINE&minPoints=40&keyword=코딩")).containsExactly("EX0188");
        assertThat(programIds("mode=OFFLINE&size=3&page=1")).containsExactly("EX0188");
        assertThat(programIds("mode=OFFLINE&size=3&page=2")).isEmpty();
    }

    @Test
    @DisplayName("비교과를 추가하면 이름·포인트가 자동으로 들어가고 학업 현황에 반영되고, 지우면 돌아온다")
    void addAndDeleteProgram() throws Exception {
        String json = add(1, "{\"programId\": \"EX0002\", \"academicYear\": 2026, \"semester\": 2}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("2026학년도 한성튜터링"))
                .andExpect(jsonPath("$.points").value(30.0))
                .andReturn().getResponse().getContentAsString();
        mvc.perform(get("/me/program-completions").header("X-User-Id", 1))
                .andExpect(jsonPath("$[*].programId",
                        contains("EX0002", "EX0188", "EX0108", "EX0139", "EX0002")));
        mvc.perform(get("/me/academic-summary").header("X-User-Id", 1))
                .andExpect(jsonPath("$.earnedTotal").value(230.0));

        Integer id = com.jayway.jsonpath.JsonPath.read(json, "$.id");
        mvc.perform(delete("/me/program-completions/" + id).header("X-User-Id", 2)).andExpect(status().isForbidden());
        mvc.perform(delete("/me/program-completions/" + id).header("X-User-Id", 1)).andExpect(status().isNoContent());
        mvc.perform(get("/me/academic-summary").header("X-User-Id", 1))
                .andExpect(jsonPath("$.earnedTotal").value(200.0));
        mvc.perform(delete("/me/program-completions/" + id).header("X-User-Id", 1)).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("COMPLETION_NOT_FOUND"));
    }

    @Test
    @DisplayName("포인트가 범위인 비교과는 받은 포인트를 적어야 한다")
    void rangedPoints() throws Exception {
        add(1, "{\"programId\": \"EX0001\", \"academicYear\": 2026, \"semester\": 2}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("받은 포인트를 적어 주세요 (안내: 5~40P)"));
        add(1, "{\"programId\": \"ex0001\", \"academicYear\": 2026, \"semester\": 2, \"points\": 15}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.programId").value("EX0001"))
                .andExpect(jsonPath("$.points").value(15.0));
    }

    @Test
    @DisplayName("목록에 없는 활동은 이름과 포인트를 직접 적는다")
    void customProgram() throws Exception {
        String body = "{\"name\": \"교내 봉사\", \"academicYear\": 2026, \"semester\": 2, \"points\": 20, "
                + "\"completionDate\": \"2026-12-20\"}";
        add(1, body).andExpect(status().isCreated())
                .andExpect(jsonPath("$.programId").value(nullValue()))
                .andExpect(jsonPath("$.completionDate").value("2026-12-20"));
        add(1, body).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("같은 학기에 이미 추가한 비교과예요"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"academicYear\": 2026, \"semester\": 2, \"points\": 10}",
            "{\"name\": \"봉사\", \"academicYear\": 2026, \"semester\": 2}",
            "{\"name\": \"봉사\", \"academicYear\": 2026, \"semester\": 2, \"points\": -5}",
            "{\"programId\": \"EX0002\", \"academicYear\": 2026, \"semester\": 3}",
            "{\"programId\": \"EX0002\", \"semester\": 1}",
            "{\"programId\": \"EX0002\", \"academicYear\": 2025, \"semester\": 1}"})  // 시드에 이미 있음
    @DisplayName("비교과 추가 입력이 틀리면 400")
    void invalidProgram(String body) throws Exception {
        add(1, body).andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_INPUT"));
    }

    @Test
    @DisplayName("없는 비교과는 404, 로그인 안 하면 401")
    void unknownProgramAndNoLogin() throws Exception {
        add(1, "{\"programId\": \"EX9999\", \"academicYear\": 2026, \"semester\": 2}")
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("PROGRAM_NOT_FOUND"));
        mvc.perform(get("/me/program-completions")).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("로드맵 블록에 연결된 비교과를 지워도 블록은 남는다")
    void deleteLinkedProgram() throws Exception {
        Integer completionId = jdbc.queryForObject("SELECT min(b.program_completion_id) FROM roadmap_blocks b "
                + "JOIN roadmaps r ON r.id = b.roadmap_id WHERE r.user_id = 2", Integer.class);
        assertThat(completionId).isNotNull();
        String count = "SELECT count(*) FROM roadmap_blocks";
        Integer before = jdbc.queryForObject(count, Integer.class);
        mvc.perform(delete("/me/program-completions/" + completionId).header("X-User-Id", 2))
                .andExpect(status().isNoContent());
        assertThat(jdbc.queryForObject(count, Integer.class)).isEqualTo(before);
        assertThat(jdbc.queryForObject(count + " WHERE program_completion_id = " + completionId, Integer.class)).isZero();
        mvc.perform(get("/me/program-completions").header("X-User-Id", 2))
                .andExpect(jsonPath("$[*].id", not(hasItem(completionId))));
    }

    private java.util.List<String> programIds(String query) throws Exception {
        String url = "/programs?" + query + (query.contains("size=") ? "" : "&size=100");
        return com.jayway.jsonpath.JsonPath.read(mvc.perform(get(url)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(), "$[*].programId");
    }

    private ResultActions add(long userId, String body) throws Exception {
        return mvc.perform(post("/me/program-completions").header("X-User-Id", userId)
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }
}
