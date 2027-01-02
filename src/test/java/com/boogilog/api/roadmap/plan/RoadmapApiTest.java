package com.boogilog.api.roadmap.plan;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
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
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

/** 시드의 2학년 학생 1번(웹공학·빅데이터)으로 로드맵 API 전체를 돌려 본다. 오늘 = 2026-12-21 로 고정 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class RoadmapApiTest {

    @Autowired
    MockMvc mvc;

    @TestBean
    Clock clock;

    static Clock clock() {
        return Clock.fixed(Instant.parse("2026-12-21T03:00:00Z"), ZoneId.of("Asia/Seoul"));
    }

    private ResultActions create(long userId, String body) throws Exception {
        return mvc.perform(post("/me/roadmaps").header("X-User-Id", userId)
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private static long id(ResultActions r, String path) throws Exception {
        return ((Number) JsonPath.read(r.andReturn().getResponse().getContentAsString(), path)).longValue();
    }

    @Test
    @DisplayName("교육과정 자료가 없는 트랙이 있으면 dataStatus 가 UNSUPPORTED 이고 준비 중이라고 알린다")
    void unsupportedTrack() throws Exception {
        create(1, "{\"title\": \"준비 중 트랙\", \"track1Id\": \"T038\", \"track2Id\": \"T028\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.dataStatus").value("UNSUPPORTED"))
                .andExpect(jsonPath("$.tracks[0].dataStatus").value("SUPPORTED"))
                .andExpect(jsonPath("$.tracks[1].name").value("인테리어디자인트랙"))
                .andExpect(jsonPath("$.tracks[1].dataStatus").value("UNSUPPORTED"))
                .andExpect(jsonPath("$.warnings[0]").value("인테리어디자인트랙은 아직 준비 중이라 전공 과목을 채우지 못했어요"));
    }

    @Test
    @DisplayName("추천 로드맵: 들은 과목 + 남은 전필 + 빈칸으로 1-1 ~ 4-2 를 채운다")
    void createRecommended() throws Exception {
        create(1, "{\"title\": \"웹하는 부기의 4년 로드맵\", \"postgradPlan\": \"백엔드 개발자\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.isPrimary").value(true))        // 첫 로드맵은 대표
                .andExpect(jsonPath("$.semesters", hasSize(8)))
                .andExpect(jsonPath("$.semesters[0].blocks[0].title").value("웹프로그래밍기초"))
                .andExpect(jsonPath("$.semesters[0].blocks[0].status").value("COMPLETED"))
                .andExpect(jsonPath("$.semesters[3].blocks[0].status").value("IN_PROGRESS"))
                // 3-1 에 웹서버프로그래밍(웹공학 전필) 이 권장 학기 그대로
                .andExpect(jsonPath("$.semesters[4].year").value(3))
                .andExpect(jsonPath("$.semesters[4].blocks[0].courseCode").value("V024004"))
                .andExpect(jsonPath("$.semesters[4].blocks[0].category").value("전필"))
                .andExpect(jsonPath("$.semesters[4].blocks[0].reason").value("웹공학트랙 전필 · 권장 3학년 1학기"
                        + " · 같은 트랙 선배 3명 중 3명이 수강"))
                // 데이터마이닝은 웹공학에선 전선이지만 빅데이터에선 전필 → 전필로 표시
                .andExpect(jsonPath("$.semesters[*].blocks[?(@.courseCode=='V022003')].category").value("전필"))
                // 학기당 18학점 넘는 학기 없음
                .andExpect(jsonPath("$.semesters[*].credits", everyItem(org.hamcrest.Matchers.lessThanOrEqualTo(18.0))))
                .andExpect(jsonPath("$.warnings", hasSize(0)))
                .andExpect(jsonPath("$.dataStatus").value("SUPPORTED"))
                .andExpect(jsonPath("$.shortfalls", hasSize(0)));   // 이대로 들으면 졸업요건 다 채움
    }

    @Test
    @DisplayName("교양 빈칸은 학번 기준으로 교필·선필교 영역 이름을 달고 나온다")
    void generalBlanksNamed() throws Exception {
        String json = create(1, "{\"title\": \"교양 빈칸\"}").andReturn().getResponse()
                .getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        List<String> titles = JsonPath.read(json, "$.semesters[*].blocks[?(@.blockType=='EMPTY')].title");
        System.out.println("EMPTY_TITLES " + titles);
        assertThat(titles).isNotEmpty();
        assertThat(titles).allMatch(t -> t.startsWith("교필") || t.startsWith("선필교") || t.startsWith("교양")
                || t.startsWith("자유"));
    }

    @Test
    @DisplayName("학기당 15학점만 듣겠다고 하면 15학점씩 채우고, 모자란 졸업학점을 알려 준다")
    void creditsPerSemester() throws Exception {
        create(1, "{\"title\": \"여유롭게\", \"creditsPerSemester\": 15}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.semesters[4].credits").value(15.0))
                // 교필 빈칸(2학점)이 섞이면 14학점인 학기도 있다
                .andExpect(jsonPath("$.semesters[7].credits", org.hamcrest.Matchers.lessThanOrEqualTo(15.0)))
                .andExpect(jsonPath("$.shortfalls[0].message", org.hamcrest.Matchers.startsWith("졸업학점")));
        // 성적우수가 아닌데 21학점을 고르면 18학점으로
        create(1, "{\"title\": \"빡세게\", \"creditsPerSemester\": 21}")
                .andExpect(jsonPath("$.semesters[4].credits").value(18.0))
                .andExpect(jsonPath("$.warnings[0]").value("21학점은 직전 학기 성적우수(평점 4.0 이상, 15학점 이상 취득, F 없음)일 때만 들을 수 있어서 18학점으로 계획했어요"));
        create(1, "{\"title\": \"x\", \"creditsPerSemester\": 30}").andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("전필이 15학점 아래로 내려가면 모자란 학점만 알려 준다")
    void shortfallAfterDelete() throws Exception {
        ResultActions created = create(1, "{\"title\": \"지워 보기\"}");
        long roadmap = id(created, "$.id");
        long block = id(created, "$.semesters[4].blocks[0].id"); // 3-1 웹서버프로그래밍
        mvc.perform(delete("/roadmap-blocks/" + block).header("X-User-Id", 1)).andExpect(status().isNoContent());
        mvc.perform(get("/roadmaps/" + roadmap).header("X-User-Id", 1))
                .andExpect(jsonPath("$.shortfalls[?(@.area=='TRACK_BUCKET')].message")
                        .value("웹공학트랙 전필 3학점 더 들어야 해요"))
                .andExpect(jsonPath("$.shortfalls[?(@.area=='TOTAL')].missing").value(2.0));
    }

    @Test
    @DisplayName("과목마다 학점을 센 트랙과 이수구분을 이름표로 준다. 트랙별로 더하면 39학점씩이다")
    void trackLabels() throws Exception {
        String json = create(1, "{\"title\": \"이름표\"}").andReturn().getResponse()
                .getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        String block = "$.semesters[*].blocks[?(@.courseCode=='%s')].trackLabel";
        assertThat(JsonPath.<List<String>>read(json, block.formatted("V024004")))
                .containsExactly("웹공학 전필");
        assertThat(JsonPath.<List<String>>read(json, block.formatted("V022003")))
                .containsExactly("빅데이터 전필");
        assertThat(
                JsonPath.<List<String>>read(json, "$.semesters[*].blocks[*].trackLabel")).contains("교양");
        for (String unit : List.of("T038", "T036")) {
            List<Number> credits = JsonPath.read(json, "$.semesters[*].blocks[?(@.unitId=='" + unit + "')].credits");
            assertThat(credits.stream().mapToDouble(Number::doubleValue).sum())
                    .isGreaterThanOrEqualTo(39.0);
        }
    }

    @Test
    @DisplayName("캡스톤디자인을 빼면 졸업 필수라고 경고하고, 두 트랙 중 하나라도 있으면 조용하다")
    void capstoneIsRequired() throws Exception {
        String created = create(1, "{\"title\": \"캡스톤\"}").andReturn().getResponse()
                .getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        long roadmap = ((Number) JsonPath.read(created, "$.id")).longValue();
        // 자동 배치에는 두 트랙 캡스톤이 다 들어 있다 → 하나만 빼면 CAPSTONE 경고 없음
        List<Integer> web = JsonPath.read(created, "$.semesters[*].blocks[?(@.courseCode=='V024008')].id");
        List<Integer> data = JsonPath.read(created, "$.semesters[*].blocks[?(@.courseCode=='V022008')].id");
        mvc.perform(delete("/roadmap-blocks/" + web.get(0)).header("X-User-Id", 1)).andExpect(status().isNoContent());
        mvc.perform(get("/roadmaps/" + roadmap).header("X-User-Id", 1))
                .andExpect(jsonPath("$.shortfalls[*].area", not(hasItem("CAPSTONE"))));
        mvc.perform(delete("/roadmap-blocks/" + data.get(0)).header("X-User-Id", 1)).andExpect(status().isNoContent());
        String message = "캡스톤디자인은 졸업 필수예요. '웹공학 캡스톤디자인', '빅데이터 캡스톤디자인' 중 하나를 넣어 주세요";
        mvc.perform(get("/roadmaps/" + roadmap).header("X-User-Id", 1))
                .andExpect(jsonPath("$.shortfalls[?(@.area=='CAPSTONE')].message").value(message));
        mvc.perform(get("/roadmaps/" + roadmap + "/check").header("X-User-Id", 1))
                .andExpect(jsonPath("$.items[?(@.message==\"" + message + "\")].severity").value("WARNING"));
    }

    @Test
    @DisplayName("빈 로드맵, 대표 바꾸기, 목록, 삭제")
    void emptyPrimaryListDelete() throws Exception {
        long first = id(create(1, "{\"title\": \"첫 로드맵\"}"), "$.id");
        long second = id(create(1, "{\"title\": \"빈 로드맵\", \"mode\": \"EMPTY\"}")
                .andExpect(jsonPath("$.isPrimary").value(false))
                .andExpect(jsonPath("$.semesters[*].blocks[*].status", not(hasItem("PLANNED")))), "$.id");

        mvc.perform(patch("/roadmaps/" + second).header("X-User-Id", 1).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"isPrimary\": true, \"title\": \"이걸로 할래\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isPrimary").value(true))
                .andExpect(jsonPath("$.title").value("이걸로 할래"));
        mvc.perform(get("/me/roadmaps").header("X-User-Id", 1))
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].id").value(first))
                .andExpect(jsonPath("$[0].isPrimary").value(false))   // 대표는 하나만
                .andExpect(jsonPath("$[1].isPrimary").value(true));

        mvc.perform(get("/roadmaps/" + first).header("X-User-Id", 2)).andExpect(status().isForbidden());
        mvc.perform(delete("/roadmaps/" + first).header("X-User-Id", 1)).andExpect(status().isNoContent());
        mvc.perform(get("/roadmaps/" + first).header("X-User-Id", 1)).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("블록 추가·옮기기·삭제하면 학기 안 순서가 1부터 다시 매겨진다")
    void blocks() throws Exception {
        long roadmap = id(create(1, "{\"title\": \"블록 연습\", \"mode\": \"EMPTY\"}"), "$.id");

        mvc.perform(post("/roadmaps/" + roadmap + "/blocks").header("X-User-Id", 1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"blockType\": \"COURSE\", \"courseCode\": \"V024004\", \"year\": 3, \"semester\": 1}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.semesters[4].blocks[0].title").value("웹서버프로그래밍"))
                .andExpect(jsonPath("$.semesters[4].blocks[0].credits").value(3.0));
        ResultActions added = mvc.perform(post("/roadmaps/" + roadmap + "/blocks").header("X-User-Id", 1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"blockType\": \"ACADEMIC_SYSTEM\", \"title\": \"교환학생\", \"year\": 3, \"semester\": 1}"))
                .andExpect(jsonPath("$.semesters[4].blocks[1].title").value("교환학생"))
                .andExpect(jsonPath("$.semesters[4].blocks[1].sortOrder").value(2));
        long exchange = id(added, "$.semesters[4].blocks[1].id");

        // 교환학생을 3-1 맨 앞으로
        mvc.perform(patch("/roadmap-blocks/" + exchange).header("X-User-Id", 1)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"sortOrder\": 1}"))
                .andExpect(jsonPath("$.semesters[4].blocks[0].title").value("교환학생"))
                .andExpect(jsonPath("$.semesters[4].blocks[1].sortOrder").value(2));
        // 3-2 로 옮기고 메모
        mvc.perform(patch("/roadmap-blocks/" + exchange).header("X-User-Id", 1)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"semester\": 2, \"note\": \"미국\"}"))
                .andExpect(jsonPath("$.semesters[4].blocks", hasSize(1)))
                .andExpect(jsonPath("$.semesters[4].blocks[0].sortOrder").value(1))
                .andExpect(jsonPath("$.semesters[5].blocks[0].note").value("미국"));

        mvc.perform(post("/roadmaps/" + roadmap + "/blocks").header("X-User-Id", 1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"blockType\": \"COURSE\", \"year\": 3, \"semester\": 1}"))
                .andExpect(status().isBadRequest());
        mvc.perform(patch("/roadmap-blocks/" + exchange).header("X-User-Id", 2)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"note\": \"x\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/roadmap-blocks/" + exchange).header("X-User-Id", 1)).andExpect(status().isNoContent());
        mvc.perform(get("/roadmaps/" + roadmap).header("X-User-Id", 1))
                .andExpect(jsonPath("$.semesters[*].blocks[*].title", not(hasItem("교환학생"))));
    }

    @Test
    @DisplayName("트랙을 안 골랐으면 추천 로드맵은 400, 트랙을 요청에 넣으면 그걸로")
    void tracksRequired() throws Exception {
        create(7, "{\"title\": \"새내기\"}").andExpect(status().isBadRequest());
        create(7, "{\"title\": \"새내기\", \"track1Id\": \"T030\", \"track2Id\": \"T038\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.semesters[*].blocks[*].courseCode", hasItem("T027005")))
                // 1-2 가 6학점뿐이라 학기당 18학점으로는 130학점까지 모자람 (교필 2학점 빈칸 때문에 4학점)
                .andExpect(jsonPath("$.shortfalls[0].area").value("TOTAL"))
                .andExpect(jsonPath("$.shortfalls[0].message").value("졸업학점 4학점이 모자라요"));
        create(7, "{\"title\": \"x\", \"track1Id\": \"T038\", \"track2Id\": \"T038\"}")
                .andExpect(status().isBadRequest());
        create(99, "{\"title\": \"x\"}").andExpect(status().isNotFound());
    }
}
