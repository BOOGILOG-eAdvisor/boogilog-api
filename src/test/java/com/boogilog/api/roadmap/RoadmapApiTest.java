package com.boogilog.api.roadmap;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/**
 * data.sql 시드(웹공학·빅데이터·게임그래픽 트랙, 가상 학생 1·2·7번)를 넣은 H2로 API 전체를 돌려 본다.
 * 1번 = 2학년 웹공학·빅데이터 "웹하는 부기", 7번 = 트랙 고민 중인 1학년 "새내기 부기"
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class RoadmapApiTest {

    @Autowired
    MockMvc mvc;

    @Test
    @DisplayName("학과·트랙 목록과 교육과정")
    void unitsAndCurriculum() throws Exception {
        mvc.perform(get("/units").param("college", "IT공과대학"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.unitId=='T038')].name").value("웹공학트랙"))
                .andExpect(jsonPath("$[?(@.unitId=='T038')].hasCurriculum").value(true));
        mvc.perform(get("/units/T038/curriculum"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(47)))
                .andExpect(jsonPath("$[0].year").value(1))
                .andExpect(jsonPath("$[?(@.courseCode=='V024004')].category").value("전필"));
        mvc.perform(get("/units/T999/curriculum")).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("트랙 위 학부(컴퓨터공학부)도 목록에 있고, 교육과정은 트랙 것을 합친다")
    void trackParentDepartment() throws Exception {
        mvc.perform(get("/units").param("college", "IT공과대학"))
                .andExpect(jsonPath("$[?(@.unitId=='D05')].name").value("컴퓨터공학부"))
                .andExpect(jsonPath("$[?(@.unitId=='D05')].hasCurriculum").value(true));
        mvc.perform(get("/units/D05/curriculum"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.courseCode=='V024004')]", hasSize(1)));
    }

    @Test
    @DisplayName("2학년 학생의 학업 현황: 남은 학점과 전필 미이수")
    void academicSummary() throws Exception {
        mvc.perform(get("/me/academic-summary").header("X-User-Id", 1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.track1").value("웹공학트랙"))
                .andExpect(jsonPath("$.track2").value("빅데이터트랙"))
                .andExpect(jsonPath("$.requiredCredits").value(130.0))
                .andExpect(jsonPath("$.earnedCredits").value(45.0))   // 이수 완료 15과목
                .andExpect(jsonPath("$.remainingCredits").value(85.0))
                .andExpect(jsonPath("$.appliedCredits").value(18.0))  // 수강 중 6과목
                .andExpect(jsonPath("$.creditCategories[0].name").value("교양"))
                .andExpect(jsonPath("$.creditCategories[0].earned").value(18.0))
                .andExpect(jsonPath("$.creditCategories[0].remaining").value(13.0))
                .andExpect(jsonPath("$.creditCategories[1].earned").value(15.0))
                .andExpect(jsonPath("$.creditCategories[1].remaining").value(24.0))
                .andExpect(jsonPath("$.creditCategories[1].details[1].category").value("전필"))
                .andExpect(jsonPath("$.creditCategories[1].details[1].remaining").value(15.0))
                .andExpect(jsonPath("$.creditCategories[2].earned").value(12.0))
                .andExpect(jsonPath("$.major.earned").value(27.0))
                // 웹프로그래밍(V024003)은 수강 중이라 미이수 목록에 없음
                .andExpect(jsonPath("$.missingRequiredCourses[*].courseCode", hasItem("V024004")))
                .andExpect(jsonPath("$.missingRequiredCourses[*].courseCode", not(hasItem("V024003"))))
                .andExpect(jsonPath("$.earnedTotal").value(200.0))
                .andExpect(jsonPath("$.recognizedTotal").value(200.0))
                .andExpect(jsonPath("$.requiredExtracurricularPoints").value(800.0));
    }

    @Test
    @DisplayName("학적 정보가 없으면 404")
    void summaryWithoutProfile() throws Exception {
        mvc.perform(get("/me/academic-summary").header("X-User-Id", 99))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").exists());
    }

    @Test
    @DisplayName("이수 과목 추가하면 학점이 늘고, 지우면 돌아온다")
    void addAndDeleteCompletion() throws Exception {
        String body = """
                { "courseCode": "V024004", "academicYear": 2027, "semester": 1, "grade": "A0" }
                """;
        String location = mvc.perform(post("/me/course-completions").header("X-User-Id", 1)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("웹서버프로그래밍"))  // 과목명·구분·학점 자동 채움
                .andExpect(jsonPath("$.category").value("전필"))
                .andExpect(jsonPath("$.credits").value(3.0))
                .andExpect(jsonPath("$.id").isNumber())
                .andReturn().getResponse().getContentAsString();
        long id = Long.parseLong(location.replaceAll(".*\"id\":(\\d+).*", "$1"));

        mvc.perform(get("/me/academic-summary").header("X-User-Id", 1))
                .andExpect(jsonPath("$.earnedCredits").value(48.0))
                .andExpect(jsonPath("$.missingRequiredCourses[*].courseCode", not(hasItem("V024004"))));

        // 같은 학기에 또 넣으면 400
        mvc.perform(post("/me/course-completions").header("X-User-Id", 1)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());
        // 남의 것은 못 지움
        mvc.perform(delete("/me/course-completions/" + id).header("X-User-Id", 2))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/me/course-completions/" + id).header("X-User-Id", 1))
                .andExpect(status().isNoContent());
        mvc.perform(get("/me/academic-summary").header("X-User-Id", 1))
                .andExpect(jsonPath("$.earnedCredits").value(45.0));
    }

    @Test
    @DisplayName("학교 데이터에 없는 과목은 과목명·이수구분이 있어야 추가된다")
    void addUnknownCourse() throws Exception {
        mvc.perform(post("/me/course-completions").header("X-User-Id", 1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "courseCode": "ZZZ0001", "academicYear": 2026, "semester": 1 }
                                """))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/me/course-completions").header("X-User-Id", 1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "courseCode": "ZZZ0001", "courseName": "글쓰기", "category": "교양",
                                  "academicYear": 2026, "semester": 1, "grade": "B+" }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.courseCode").value("ZZZ0001"));
        mvc.perform(post("/me/course-completions").header("X-User-Id", 1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "courseCode": "V024004", "academicYear": 2026, "semester": 1, "grade": "S+" }
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("트랙 고민 중인 1학년: 잘하는 트랙(웹) vs 되고 싶은 트랙(게임그래픽) 조합 제안")
    void recommendForFreshman() throws Exception {
        mvc.perform(post("/recommendations/tracks").header("X-User-Id", 7)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "admissionUnitId": "T045", "careerCategory": "게임·그래픽",
                                  "interests": ["게임", "그림", "코딩"],
                                  "assessment": { "source": "고용24 직업선호도", "topJobs": ["게임 그래픽 디자이너"] } }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.byGrades[0].unitId").value("T038"))
                .andExpect(jsonPath("$.byGrades[0].score").value(62))
                .andExpect(jsonPath("$.byGrades[0].reason").value("논리적 사고와 프로그래밍 B+ 등 관련 과목 2개 평균 B0"))
                .andExpect(jsonPath("$.byCareer[0].unitId").value("T030"))
                .andExpect(jsonPath("$.byCareer[0].score").value(80))
                .andExpect(jsonPath("$.combination.type").value("COMBINE"))
                .andExpect(jsonPath("$.combination.track1.unitId").value("T030"))
                .andExpect(jsonPath("$.combination.track2.unitId").value("T038"))
                .andExpect(jsonPath("$.seniors[0].unitId").value("T030"))
                .andExpect(jsonPath("$.byCareer[0].dataStatus").value("SUPPORTED"))
                .andExpect(jsonPath("$.preparing[*].unitId", not(hasItem("T030"))));
    }

    @Test
    @DisplayName("교육과정 자료가 없는 트랙은 추천과 섞지 않고 preparing 에 UNSUPPORTED 로 따로 준다")
    void preparingTracks() throws Exception {
        // 인테리어디자인트랙은 교육과정 자료가 없다
        mvc.perform(post("/recommendations/tracks").contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"careerCategory\": \"인테리어\" }"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.preparing[0].unitId").value("T028"))
                .andExpect(jsonPath("$.preparing[0].dataStatus").value("UNSUPPORTED"))
                .andExpect(jsonPath("$.byCareer[*].unitId", not(hasItem("T028"))));
        mvc.perform(get("/units")).andExpect(jsonPath("$[?(@.unitId=='T028')].dataStatus").value("UNSUPPORTED"));
    }

    @Test
    @DisplayName("로그인 전 온보딩: 요청에 넣은 성적으로 추천")
    void recommendWithoutLogin() throws Exception {
        mvc.perform(post("/recommendations/tracks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "careerCategory": "데이터 분석",
                                  "grades": [ { "courseCode": "CTE0001", "grade": "A+" } ] }
                                """))
                .andExpect(status().isOk())
                // 컴퓨터프로그래밍은 모바일·빅데이터 공통 전공기초라 성적은 공동 1등
                .andExpect(jsonPath("$.byGrades[*].unitId", hasItem("T036")))
                .andExpect(jsonPath("$.byGrades[0].reason").value("컴퓨터프로그래밍 A+"))
                .andExpect(jsonPath("$.byCareer[0].unitId").value("T036"))
                .andExpect(jsonPath("$.combination.type").value("SAME"))
                .andExpect(jsonPath("$.combination.track1.unitId").value("T036"));
        mvc.perform(post("/recommendations/tracks").contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"admissionUnitId\": \"NOPE\" }"))
                .andExpect(status().isBadRequest());
    }
}
