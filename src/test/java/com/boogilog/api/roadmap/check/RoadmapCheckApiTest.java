package com.boogilog.api.roadmap.check;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.convention.TestBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/** 시드 학생 1번의 빈 로드맵에 블록을 넣어 가며 검사 결과를 본다. 오늘 = 2026-12-21 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class RoadmapCheckApiTest {

    @Autowired
    MockMvc mvc;

    @TestBean
    Clock clock;

    static Clock clock() {
        return Clock.fixed(Instant.parse("2026-12-21T03:00:00Z"), ZoneId.of("Asia/Seoul"));
    }

    private long emptyRoadmap() throws Exception {
        String body = mvc.perform(post("/me/roadmaps").header("X-User-Id", 1).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\": \"검사용\", \"mode\": \"EMPTY\"}"))
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    private void add(long roadmap, String json) throws Exception {
        mvc.perform(post("/roadmaps/" + roadmap + "/blocks").header("X-User-Id", 1)
                .contentType(MediaType.APPLICATION_JSON).content(json)).andExpect(status().isCreated());
    }

    @Test
    @DisplayName("자동으로 만든 로드맵은 오류·경고가 없다")
    void recommendedRoadmapIsClean() throws Exception {
        String body = mvc.perform(post("/me/roadmaps").header("X-User-Id", 1).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\": \"자동\"}"))
                .andReturn().getResponse().getContentAsString();
        long id = ((Number) JsonPath.read(body, "$.id")).longValue();
        mvc.perform(get("/roadmaps/" + id + "/check").header("X-User-Id", 1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.errorCount").value(0))
                .andExpect(jsonPath("$.warningCount").value(0));
    }

    @Test
    @DisplayName("개설 학기·중복·학점 한도·비교과·졸업요건을 한 번에 알려 준다")
    void findsProblems() throws Exception {
        long id = emptyRoadmap();
        // 웹서버프로그래밍은 2026년 1학기에만 열림 → 3-2 에 넣으면 경고
        add(id, "{\"blockType\": \"COURSE\", \"courseCode\": \"V024004\", \"year\": 3, \"semester\": 2}");
        // 객체지향언어1 은 이미 들음
        add(id, "{\"blockType\": \"COURSE\", \"courseCode\": \"V020001\", \"year\": 3, \"semester\": 1}");
        // 3-1 을 21학점으로 (이미 3 + 6과목 18)
        for (String code : new String[] {"V020013", "V020014", "V020015", "V021004", "V022003", "V020012"}) {
            add(id, "{\"blockType\": \"COURSE\", \"courseCode\": \"" + code + "\", \"year\": 3, \"semester\": 1}");
        }
        // 비교과 3-1 에 450P
        add(id, "{\"blockType\": \"EXTRACURRICULAR\", \"title\": \"해커톤\", \"points\": 450, \"year\": 3, \"semester\": 1}");

        mvc.perform(get("/roadmaps/" + id + "/check").header("X-User-Id", 1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[?(@.type=='CREDIT_LIMIT')].message")
                        .value("3학년 1학기가 21학점이에요. 한도 18학점을 넘어요"))
                .andExpect(jsonPath("$.items[?(@.type=='OFFERING' && @.courseCode=='V024004')].message")
                        .value("'웹서버프로그래밍' 2026년엔 1학기에만 열렸어요. 2학기엔 안 열릴 수 있어요"))
                .andExpect(jsonPath("$.items[?(@.type=='DUPLICATE')].courseCode").value("V020001"))
                .andExpect(jsonPath("$.items[?(@.type=='EXTRA_POINTS')].message")
                        .value("3학년 1학기 비교과 50P는 이월 한도(200P)도 넘어서 인정받지 못해요"))
                .andExpect(jsonPath("$.items[?(@.type=='GRADUATION')]").isNotEmpty())
                .andExpect(jsonPath("$.items[0].severity").value("ERROR"));
    }

    @Test
    @DisplayName("남의 로드맵은 검사 못 함")
    void forbidden() throws Exception {
        long id = emptyRoadmap();
        mvc.perform(get("/roadmaps/" + id + "/check").header("X-User-Id", 2)).andExpect(status().isForbidden());
    }
}
