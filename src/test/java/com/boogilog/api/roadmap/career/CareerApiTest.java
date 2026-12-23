package com.boogilog.api.roadmap.career;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.boogilog.api.roadmap.school.AcademicUnit;
import com.boogilog.api.roadmap.school.AcademicUnitRepository;
import jakarta.persistence.EntityManager;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

/** 1번 = 2학년 웹공학·빅데이터, 7번 = 트랙을 안 고른 상상력인재학부 1학년, 2·3·6·13번 = 선배 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class CareerApiTest {

    @Autowired
    MockMvc mvc;
    @Autowired
    TrackCareerCatalog catalog;
    @Autowired
    AcademicUnitRepository unitRepository;
    @Autowired
    JdbcTemplate jdbc;
    @Autowired
    EntityManager em;

    private ResultActions suggest(Integer userId, String body) throws Exception {
        var request = post("/careers/suggestions").contentType(MediaType.APPLICATION_JSON).content(body);
        return mvc.perform(userId == null ? request : request.header("X-User-Id", userId));
    }

    @Test
    @DisplayName("트랙가이드북 진로 자료: 61개 트랙·학과가 모두 있고 ID 가 학과 표와 맞는다")
    void catalogMatchesUnits() {
        Set<String> units = catalog.all().stream().map(TrackCareer::unitId).collect(Collectors.toSet());
        assertThat(units).hasSize(61);
        assertThat(unitRepository.findAllById(units)).extracting(AcademicUnit::getUnitId)
                .containsExactlyInAnyOrderElementsOf(units);
        assertThat(units).allSatisfy(id -> assertThat(catalog.all())
                .anyMatch(c -> c.unitId().equals(id) && c.priority() == TrackCareer.TARGET_JOB));
    }

    @Test
    @DisplayName("트랙별 진로 목록은 목표양성인력이 먼저")
    void careersOfTrack() throws Exception {
        mvc.perform(get("/careers").param("unitId", "T038"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].career").value("풀스택 엔지니어(front-end, back-end)"))
                .andExpect(jsonPath("$[0].unitName").value("웹공학트랙"))
                .andExpect(jsonPath("$[0].priority").value(1))
                .andExpect(jsonPath("$[*].unitId", everyItem(is("T038"))));
        mvc.perform(get("/careers").param("unitId", "T999")).andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("같은 트랙 선배들이 많이 고른 진로: 나와 비공개 선배는 빼고, 띄어쓰기가 달라도 같이 센다")
    void popularInTrack() throws Exception {
        mvc.perform(get("/careers/popular").header("X-User-Id", 1).param("unitId", "T038"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[?(@.career=='백엔드 개발자')].count").value(1));

        jdbc.update("update student_profiles set desired_career = '백엔드개발자' where user_id = 3");
        jdbc.update("update user_privacy_settings set visibility = 'PRIVATE' where user_id = 6");
        em.clear(); // 앞 요청에서 읽어 둔 값 대신 바뀐 값을 다시 읽게 한다
        mvc.perform(get("/careers/popular").header("X-User-Id", 1).param("unitId", "T038"))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].career").value("백엔드 개발자"))
                .andExpect(jsonPath("$[0].count").value(2));
    }

    @Test
    @DisplayName("같은 과(DEPARTMENT)로 넓히면 같은 학부의 다른 트랙 선배도 센다")
    void popularInDepartment() throws Exception {
        // 디지털콘텐츠·가상현실트랙 선배는 없지만 컴퓨터공학부 선배는 있다
        mvc.perform(get("/careers/popular").param("unitId", "T037"))
                .andExpect(jsonPath("$", empty()));
        mvc.perform(get("/careers/popular").param("unitId", "T037").param("scope", "DEPARTMENT"))
                .andExpect(jsonPath("$[*].career", hasItem("백엔드 개발자")))
                .andExpect(jsonPath("$[*].career", not(hasItem("게임 원화가"))));
    }

    @Test
    @DisplayName("명세 예시: 웹·서버·클라우드를 고르면 클라우드 개발자가 1등, 인기 진로도 같이 온다")
    void suggestions() throws Exception {
        suggest(null, """
                { "keywords": ["웹", "서버", "클라우드"], "unitIds": ["T038", "T036"], "topJobs": [] }""")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.suggestions[0].career").value("클라우드 개발자"))
                .andExpect(jsonPath("$.suggestions[0].unitId").value("T038"))
                .andExpect(jsonPath("$.suggestions[0].reason")
                        .value("키워드 서버·클라우드와 웹공학트랙 목표양성인력 일치"))
                .andExpect(jsonPath("$.popular[0].career").value("백엔드 개발자"));
    }

    @Test
    @DisplayName("트랙을 안 고른 1학년은 모든 트랙에서 찾는다")
    void suggestionsForUndecidedFreshman() throws Exception {
        suggest(7, """
                { "keywords": ["게임", "그림"] }""")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.suggestions", hasSize(10)))
                .andExpect(jsonPath("$.suggestions[*].unitId", hasItem("T030")))
                .andExpect(jsonPath("$.popular.length()", greaterThanOrEqualTo(4)));
        suggest(1, """
                { "keywords": ["게임"] }""")
                .andExpect(jsonPath("$.suggestions[*].unitId", not(hasItem("T030"))));
    }

    @Test
    @DisplayName("키워드도 적성검사 직업도 없으면 400")
    void needsKeyword() throws Exception {
        suggest(null, "{ \"keywords\": [\" \"], \"unitIds\": [\"T038\"] }").andExpect(status().isBadRequest());
        suggest(null, "{ \"keywords\": [\"웹\"], \"unitIds\": [\"T999\"] }").andExpect(status().isBadRequest());
    }
}
