package com.boogilog.api.roadmap.plan;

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
                .andExpect(jsonPath("$.semesters[4].blocks[0].reason").value("웹공학트랙 전필 · 권장 3학년 1학기"))
                // 데이터마이닝은 웹공학에선 전선이지만 빅데이터에선 전필 → 전필로 표시
                .andExpect(jsonPath("$.semesters[*].blocks[?(@.courseCode=='V022003')].category").value("전필"))
                // 학기당 18학점 넘는 학기 없음
                .andExpect(jsonPath("$.semesters[*].credits", everyItem(org.hamcrest.Matchers.lessThanOrEqualTo(18.0))))
                .andExpect(jsonPath("$.warnings", hasSize(0)));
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
                .andExpect(jsonPath("$.warnings[0]").exists()); // 1-2 가 6학점뿐이라 130학점까지 모자람 안내
        create(7, "{\"title\": \"x\", \"track1Id\": \"T038\", \"track2Id\": \"T038\"}")
                .andExpect(status().isBadRequest());
        create(99, "{\"title\": \"x\"}").andExpect(status().isNotFound());
    }
}
