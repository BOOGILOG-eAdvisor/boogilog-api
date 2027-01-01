package com.boogilog.api.roadmap.recommend;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.in;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

/** 시드 데이터로 조합 추천 점수·범위·입학 학과 우선을 확인한다 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class TrackComboApiTest {

    private static final List<String> COMPUTER = List.of("T035", "T036", "T038");

    @Autowired
    MockMvc mvc;

    private ResultActions recommend(String body) throws Exception {
        return mvc.perform(post("/recommendations/tracks").contentType(MediaType.APPLICATION_JSON).content(body))
                .andDo(print());
    }

    @Test
    @DisplayName("컴퓨터공학부 1학년: 웹공학이 1등이고 항목별 근거를 준다")
    void computerStudent() throws Exception {
        recommend("""
                { "admissionUnitId": "T038", "careerCategory": "백엔드 개발자", "interests": ["웹", "서버", "데이터"],
                  "assessment": { "hollandCode": "IC" }, "grades": [ { "courseCode": "CTE0002" } ], "scope": "DEPARTMENT" }
                """)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.scope").value("DEPARTMENT"))
                .andExpect(jsonPath("$.combos", hasSize(3)))
                .andExpect(jsonPath("$.combos[0].track1.unitId").value("T038"))
                .andExpect(jsonPath("$.combos[0].track2.unitId").value("T036"))
                .andExpect(jsonPath("$.combos[0].track1.seniorRate").value(100))
                .andExpect(jsonPath("$.combos[0].track1.matchedCourses", contains("웹프로그래밍기초")))
                .andExpect(jsonPath("$.combos[0].reason", containsString("관심 분야")))
                .andExpect(jsonPath("$.combos[*].track1.unitId", everyItem(in(COMPUTER))))
                .andExpect(jsonPath("$.combos[*].track2.unitId", everyItem(in(COMPUTER))));
    }

    @Test
    @DisplayName("학교 전체: 게임을 좋아하는 컴퓨터공학부 학생은 1트랙 컴퓨터공학부 + 2트랙 게임그래픽")
    void otherDepartmentAsSecondTrack() throws Exception {
        String body = """
                { "admissionUnitId": "T038", "careerCategory": "게임 원화가", "interests": ["게임", "캐릭터"],
                  "assessment": { "hollandCode": "AR" }, "scope": "%s" }
                """;
        recommend(body.formatted("SCHOOL"))
                .andExpect(jsonPath("$.combos[*].track1.unitId", everyItem(in(COMPUTER))))
                .andExpect(jsonPath("$.combos[0].track2.unitId").value("T030"))
                .andExpect(jsonPath("$.combination.track1.unitId", in(COMPUTER)))
                .andExpect(jsonPath("$.combination.track2.unitId").value("T030"));
        recommend(body.formatted("DEPARTMENT"))
                .andExpect(jsonPath("$.combos[*].track2.unitId", not(hasItem("T030"))))
                .andExpect(jsonPath("$.byCareer[*].unitId", not(hasItem("T030"))));
    }

    @Test
    @DisplayName("학부를 안 정한 상상력인재학부는 학교 전체로 추천하고 알려 준다. 입학 학과는 프로필에서 찾는다")
    void undecidedDepartment() throws Exception {
        mvc.perform(post("/recommendations/tracks").header("X-User-Id", 7).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "careerCategory": "게임·그래픽", "interests": ["게임", "그림"], "scope": "DEPARTMENT" }
                                """)).andDo(print())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.scope").value("SCHOOL"))
                .andExpect(jsonPath("$.notice", containsString("학교 전체")))
                .andExpect(jsonPath("$.combos[0].track1.unitId").value("T030"));
    }

    @Test
    @DisplayName("교육과정 자료가 없는 학부(기계전자공학부)는 안내를 준다")
    void departmentWithoutCurriculum() throws Exception {
        recommend("{ \"admissionUnitId\": \"T039\", \"interests\": [\"웹\"], \"scope\": \"DEPARTMENT\" }")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.combos", hasSize(0)))
                .andExpect(jsonPath("$.notice", containsString("준비")));
        recommend("{ \"admissionUnitId\": \"T039\", \"interests\": [\"웹\"] }")
                .andExpect(jsonPath("$.combos[0].track1.unitId").value("T038"))
                .andExpect(jsonPath("$.notice", containsString("준비")));
    }

    @Test
    @DisplayName("입학 학과 없이 우리 학부를 고르거나 흥미유형이 이상하면 400")
    void badRequests() throws Exception {
        recommend("{ \"interests\": [\"웹\"], \"scope\": \"DEPARTMENT\" }").andExpect(status().isBadRequest());
        recommend("{ \"assessment\": { \"hollandCode\": \"XZ\" } }").andExpect(status().isBadRequest());
        recommend("{ \"scope\": \"MOON\" }").andExpect(status().isBadRequest());
    }
}
