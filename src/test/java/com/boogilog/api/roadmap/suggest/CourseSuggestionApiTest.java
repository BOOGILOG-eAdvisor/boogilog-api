package com.boogilog.api.roadmap.suggest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.convention.TestBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

/** 시드의 2학년 학생 1번(웹공학·빅데이터)의 남은 졸업학점 과목 추천. 오늘 = 2026-12-21 로 고정 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class CourseSuggestionApiTest {

    @Autowired
    MockMvc mvc;

    @TestBean
    Clock clock;

    static Clock clock() {
        return Clock.fixed(Instant.parse("2026-12-21T03:00:00Z"), ZoneId.of("Asia/Seoul"));
    }

    private String send(MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request.header("X-User-Id", 1)).andReturn().getResponse()
                .getContentAsString(StandardCharsets.UTF_8);
    }

    private String createRoadmap() throws Exception {
        return send(post("/me/roadmaps").contentType(MediaType.APPLICATION_JSON).content("{\"title\": \"추천\"}"));
    }

    private static long roadmapId(String json) {
        return ((Number) JsonPath.read(json, "$.id")).longValue();
    }

    private String suggest(long roadmap, String keyword) throws Exception {
        MockHttpServletRequestBuilder request = get("/roadmaps/" + roadmap + "/course-suggestions");
        return send(keyword == null ? request : request.param("keyword", keyword));
    }

    @Test
    @DisplayName("전필을 15학점 채운 로드맵이면 남은 전필을 도움 되는 과목으로 추천하고, 로드맵에 있는 과목은 안 나온다")
    void suggestsLeftoverRequired() throws Exception {
        String created = createRoadmap();
        String json = suggest(roadmapId(created), null);
        List<String> codes = JsonPath.read(json, "$.courses[*].courseCode");
        List<String> inRoadmap = JsonPath.read(created, "$.semesters[*].blocks[*].courseCode");
        List<String> reasons = JsonPath.read(json, "$.courses[?(@.category=='전필')].reason");
        assertThat(codes).isNotEmpty().doesNotHaveDuplicates().doesNotContainAnyElementsOf(inRoadmap);
        assertThat(reasons).isNotEmpty().anyMatch(r -> r.contains("전필이라 전공에 도움이 됨"))
                .noneMatch(r -> r.contains("모자람"));
        double free = JsonPath.<Number>read(json, "$.freeCredits").doubleValue();
        assertThat(free).isPositive();
        assertThat(JsonPath.<String>read(json, "$.message")).contains("듣고 싶은 과목으로 채워도 돼요");
    }

    @Test
    @DisplayName("듣고 싶은 것을 적으면 다른 트랙 과목도 찾아 주고, 못 찾으면 내 트랙 과목을 추천한다")
    void suggestsWhatStudentWants() throws Exception {
        long roadmap = roadmapId(createRoadmap());
        String game = suggest(roadmap, "게임");
        assertThat(JsonPath.<List<String>>read(game, "$.courses[*].reason")).isNotEmpty()
                .allMatch(r -> r.startsWith("듣고 싶다고 한 '게임' 관련 과목"));
        assertThat(JsonPath.<List<String>>read(game, "$.courses[*].unitId")).contains("T030");

        // 이름에 그대로 있는 과목이 비슷한 말로 맞은 과목보다 먼저
        assertThat(JsonPath.<String>read(suggest(roadmap, "법"), "$.courses[0].name")).isEqualTo("법경제학");

        String none = suggest(roadmap, "우주비행");
        assertThat(JsonPath.<String>read(none, "$.message")).endsWith("'우주비행' 과목은 못 찾아서 내 트랙 과목을 추천해요");
        assertThat(JsonPath.<List<String>>read(none, "$.courses[*].unitId")).isNotEmpty()
                .allMatch(u -> List.of("T036", "T038").contains(u));
    }

    @Test
    @DisplayName("전필이 모자라면 채울 수 있는 전필이 먼저 나온다")
    void shortRequiredComesFirst() throws Exception {
        String created = createRoadmap();
        List<Integer> block = JsonPath.read(created, "$.semesters[*].blocks[?(@.courseCode=='V024004')].id");
        send(delete("/roadmap-blocks/" + block.get(0)));
        String json = suggest(roadmapId(created), null);
        assertThat(JsonPath.<String>read(json, "$.courses[0].category")).isEqualTo("전필");
        assertThat(JsonPath.<String>read(json, "$.courses[0].reason")).contains("웹공학트랙 전필 학점이 아직 모자람");
    }

    @Test
    @DisplayName("캡스톤디자인이 빠지면 맨 먼저 추천한다")
    void missingCapstoneComesFirst() throws Exception {
        String created = createRoadmap();
        for (String code : List.of("V024008", "V022008")) {
            List<Integer> block = JsonPath.read(created, "$.semesters[*].blocks[?(@.courseCode=='" + code + "')].id");
            send(delete("/roadmap-blocks/" + block.get(0)));
        }
        assertThat(JsonPath.<String>read(suggest(roadmapId(created), null), "$.courses[0].reason"))
                .startsWith("졸업 필수인 캡스톤디자인이 아직 없음");
    }

    @Test
    @DisplayName("남의 로드맵은 403, limit 은 1~30")
    void ownerAndLimit() throws Exception {
        long roadmap = roadmapId(createRoadmap());
        mvc.perform(get("/roadmaps/" + roadmap + "/course-suggestions").header("X-User-Id", 2))
                .andExpect(status().isForbidden());
        mvc.perform(get("/roadmaps/" + roadmap + "/course-suggestions?limit=0").header("X-User-Id", 1))
                .andExpect(jsonPath("$.courses.length()").value(1));
    }
}
