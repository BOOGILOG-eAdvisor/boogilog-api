package com.boogilog.api.roadmap.school;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.boogilog.api.roadmap.recommend.TrackProfile;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/** 20개 트랙·학과 교육과정 시드가 추천·로드맵까지 이어지는지 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AllTracksSeedTest {

    @Autowired
    MockMvc mvc;
    @Autowired
    JdbcTemplate jdbc;
    @Autowired
    CurriculumCourseRepository curriculumRepository;

    @Test
    @DisplayName("트랙·학과 20개의 과목 수가 엑셀과 같고, 모두 추천 진로가 있다")
    void everyUnitHasCurriculumAndCareers() {
        Map<String, Long> rows = curriculumRepository.findAll().stream()
                .collect(Collectors.groupingBy(CurriculumCourse::getAcademicUnitId, Collectors.counting()));
        assertThat(rows).containsExactlyInAnyOrderEntriesOf(Map.ofEntries(
                Map.entry("T003", 19L), Map.entry("T004", 20L), Map.entry("T012", 37L), Map.entry("T015", 26L),
                Map.entry("T016", 25L), Map.entry("T017", 28L), Map.entry("T018", 26L), Map.entry("T025", 21L),
                Map.entry("T026", 23L), Map.entry("T027", 33L), Map.entry("T030", 32L), Map.entry("T031", 23L),
                Map.entry("T035", 45L), Map.entry("T036", 45L), Map.entry("T038", 47L), Map.entry("T046", 32L),
                Map.entry("T047", 35L), Map.entry("T048", 37L), Map.entry("T051", 30L),
                Map.entry("T059", 13L)));  // 28과목 중 코드가 없는 15과목은 뺌
        assertThat(TrackProfile.DEFAULTS.keySet()).isEqualTo(rows.keySet());
        assertThat(TrackProfile.DEFAULTS.values()).allSatisfy(p -> {
            assertThat(p.careers()).isNotEmpty();
            assertThat(p.keywords()).isNotEmpty().doesNotContain("개발자", "전문가", "디자이너");
        });
        assertThat(curriculumRepository.findAll()).extracting(CurriculumCourse::getCompletionCategory)
                .containsOnly("전기", "전필", "전선");
    }

    @Test
    @DisplayName("법&정책의 행정법Ⅰ과 Ⅱ는 다른 과목이다")
    void administrativeLawCodesAreSeparated() throws Exception {
        mvc.perform(get("/units/T018/curriculum"))
                .andExpect(jsonPath("$[?(@.courseCode=='R016014')].category").value("전필"))
                .andExpect(jsonPath("$[?(@.courseCode=='R010125')].category").value("전선"));
    }

    @Test
    @DisplayName("대응표에만 나온 학기는 개설 기록에 넣지 않는다")
    void mappingTableOnlyIsNotOffered() {
        assertThat(jdbc.queryForList("SELECT semester FROM course_offerings WHERE course_code = 'Y030022'",
                Integer.class)).containsExactly(2);
    }

    @ParameterizedTest
    @CsvSource({"패션 디자이너,T025", "금융·투자,T016", "공무원,T017", "모바일 앱,T035", "UX 디자이너,T031",
            "영상·애니메이션,T027", "한국어 교사,T003", "역사·전시,T004", "데이터 분석,T036", "법률·정책,T018",
            "게임·그래픽,T030", "웹 백엔드,T038"})
    @DisplayName("희망 진로마다 어울리는 트랙이 1등")
    void careerLeadsToTrack(String career, String unitId) throws Exception {
        mvc.perform(recommend("{ \"careerCategory\": \"" + career + "\" }"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.byCareer[0].unitId").value(unitId));
    }

    @Test
    @DisplayName("학과·전공은 자기 학과로 입학한 학생에게만 추천한다")
    void departmentsOnlyForTheirOwnStudents() throws Exception {
        mvc.perform(recommend("{ \"admissionUnitId\": \"T045\", \"careerCategory\": \"발레 무용\" }"))
                .andExpect(jsonPath("$.byCareer[*].unitId", not(hasItem("T012"))));
        mvc.perform(recommend("{ \"admissionUnitId\": \"T012\", \"careerCategory\": \"발레 무용\" }"))
                .andExpect(jsonPath("$.byCareer[0].unitId").value("T012"));
    }

    /** 학과 하나만 이수(심화전공): 78학점, 창의융합대학 학과는 전필 21 */
    @ParameterizedTest
    @CsvSource({"T012,15,60", "T046,21,54", "T047,21,54", "T048,21,54", "T051,15,60", "T059,15,60"})
    @DisplayName("학과 학생은 39학점이 아니라 78학점 기준으로 계산한다")
    void singleMajorNeeds78(String unitId, double required, double elective) throws Exception {
        long user = newStudent(unitId, List.of(unitId));
        mvc.perform(get("/me/academic-summary").header("X-User-Id", user))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.creditCategories[1].required").value(78.0))
                .andExpect(jsonPath("$.creditCategories[1].details[0].required").value(3.0))
                .andExpect(jsonPath("$.creditCategories[1].details[1].required").value(required))
                .andExpect(jsonPath("$.creditCategories[1].details[2].required").value(elective));
        // 과목이 13개뿐인 영상엔터만 "모자라요" 안내가 뜬다
        mvc.perform(createRoadmap(user))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.warnings", "T059".equals(unitId)
                        ? hasItem(startsWith("영상엔터테인먼트학과 교육과정 과목만으로는"))
                        : not(hasItem(startsWith("교육과정 과목만으로는")))));
    }

    @Test
    @DisplayName("트랙 14개의 모든 조합(순서 포함)에서 졸업요건이 채워진 로드맵이 나온다")
    void everyTrackPairMakesCompleteRoadmap() throws Exception {
        List<String> tracks = List.of("T003", "T004", "T015", "T016", "T017", "T018", "T025", "T026", "T027", "T030",
                "T031", "T035", "T036", "T038");
        for (String track1 : tracks) {
            for (String track2 : tracks) {
                if (track1.equals(track2)) {
                    continue;
                }
                jdbc.update("DELETE FROM student_tracks WHERE user_id = 900");
                jdbc.update("DELETE FROM student_profiles WHERE user_id = 900");
                mvc.perform(createRoadmap(newStudent("T045", List.of(track1, track2))))
                        .andExpect(status().isCreated())
                        .andExpect(jsonPath("$.shortfalls").isEmpty())
                        .andExpect(jsonPath("$.warnings").isEmpty())
                        .andExpect(jsonPath("$.semesters[*].credits", everyItem(
                                org.hamcrest.Matchers.lessThanOrEqualTo(18.0))));
            }
        }
    }

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder recommend(String body) {
        return post("/recommendations/tracks").contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder createRoadmap(long user) {
        return post("/me/roadmaps").header("X-User-Id", user).contentType(MediaType.APPLICATION_JSON)
                .content("{ \"title\": \"테스트\" }");
    }

    /** 2027학년도 입학 예정자 (테스트 시점이 2026-12 라 8학기를 모두 비운 상태로 시작) */
    private long newStudent(String admissionUnit, List<String> units) {
        long id = 900;
        jdbc.update("INSERT INTO student_profiles (user_id, student_number, admission_year, current_grade, "
                + "admission_unit_id, admission_type) VALUES (?, 'TEST900', 2027, 1, ?, '신입학')", id, admissionUnit);
        for (int i = 0; i < units.size(); i++) {
            jdbc.update("INSERT INTO student_tracks (user_id, track_slot, academic_unit_id) VALUES (?, ?, ?)",
                    id, i + 1, units.get(i));
        }
        return id;
    }
}
