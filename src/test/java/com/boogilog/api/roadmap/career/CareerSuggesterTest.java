package com.boogilog.api.roadmap.career;

import static org.assertj.core.api.Assertions.assertThat;

import com.boogilog.api.roadmap.career.dto.CareerSuggestionResponse.Suggestion;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class CareerSuggesterTest {

    private static final Map<String, String> TRACKS = Map.of("T038", "웹공학트랙", "T036", "빅데이터트랙");
    private static final List<TrackCareer> CAREERS = List.of(
            new TrackCareer("T038", 1, "풀스택 엔지니어(front-end, back-end)"),
            new TrackCareer("T038", 1, "클라우드 개발자"),
            new TrackCareer("T038", 1, "시스템 운영 및 관리자"),
            new TrackCareer("T036", 1, "데이터베이스 엔지니어"),
            new TrackCareer("T036", 2, "클라우드 데이터 엔지니어"),
            new TrackCareer("T036", 2, "백엔드 개발자"),
            new TrackCareer("T030", 1, "클라우드 게임 전문가"));

    private static List<Suggestion> suggest(List<String> keywords, List<String> topJobs) {
        return CareerSuggester.suggest(CAREERS, TRACKS, keywords, topJobs);
    }

    @Test
    @DisplayName("이름에 키워드가 있는 진로 > 비슷한 말이 있는 진로 > 트랙만 맞는 진로 순")
    void ranksByMatchStrength() {
        List<Suggestion> result = suggest(List.of("웹", "서버", "클라우드"), null);

        assertThat(result).extracting(Suggestion::career)
                .containsExactly("클라우드 개발자", "클라우드 데이터 엔지니어", "풀스택 엔지니어(front-end, back-end)",
                        "시스템 운영 및 관리자", "백엔드 개발자");
        // 0.7×1.0 + 0.3×(클라우드 1.0 + 서버 0.8 + 웹 0.5)/3
        assertThat(result.get(0).score()).isEqualTo(93);
    }

    @Test
    @DisplayName("고른 트랙의 진로만 나오고, 진출 분야(2순위)는 같은 조건의 목표양성인력보다 낮다")
    void respectsTracksAndPriority() {
        List<Suggestion> result = suggest(List.of("클라우드"), null);

        assertThat(result).extracting(Suggestion::career).containsExactly("클라우드 개발자", "클라우드 데이터 엔지니어");
        assertThat(result).extracting(Suggestion::score).containsExactly(100, 90);
        assertThat(result.get(0).reason()).isEqualTo("키워드 클라우드와 웹공학트랙 목표양성인력 일치");
        assertThat(result.get(1).reason()).isEqualTo("키워드 클라우드와 빅데이터트랙 진출 분야 일치");
    }

    @Test
    @DisplayName("적성검사 직업은 선택: 넣으면 30% 반영하고, '개발자'처럼 흔한 말만 같으면 세지 않는다")
    void topJobsAreOptional() {
        assertThat(suggest(null, List.of("데이터베이스엔지니어")).get(0))
                .satisfies(s -> assertThat(s.career()).isEqualTo("데이터베이스 엔지니어"))
                .satisfies(s -> assertThat(s.score()).isEqualTo(100));
        assertThat(suggest(null, List.of("게임 개발자"))).isEmpty();
        // 0.7×1.0 + 0.3×0
        assertThat(suggest(List.of("클라우드"), List.of("간호사")).get(0).score()).isEqualTo(70);
    }

    @Test
    @DisplayName("다른 말 속에 우연히 든 글자는 맞은 것으로 보지 않는다")
    void ignoresAccidentalMatches() {
        List<TrackCareer> careers = List.of(new TrackCareer("T1", 1, "정책 연구원"), new TrackCareer("T1", 1, "백화점VMD"),
                new TrackCareer("T1", 1, "비법전문 컨설턴트"));
        Map<String, String> tracks = Map.of("T1", "가나트랙");
        assertThat(CareerSuggester.suggest(careers, tracks, List.of("책"), null)).isEmpty();
        assertThat(CareerSuggester.suggest(careers, tracks, List.of("MD"), null)).isEmpty();
        // "법"은 비슷한 말 "정책"으로만 맞는다
        assertThat(CareerSuggester.suggest(careers, tracks, List.of("법"), null))
                .extracting(Suggestion::career).containsExactly("정책 연구원");
    }

    @Test
    @DisplayName("직업이 아니라 산업 분야만 적힌 것은 추천하지 않는다")
    void skipsIndustryNames() {
        List<TrackCareer> careers = List.of(new TrackCareer("T059", 1, "게임 회사 등 엔터테인먼트 산업 분야"));
        assertThat(CareerSuggester.suggest(careers, Map.of("T059", "영상엔터테인먼트학과"), List.of("게임"), null)).isEmpty();
    }

    @Test
    @DisplayName("같은 진로가 두 트랙에 있으면 한 번만 나온다")
    void removesDuplicates() {
        List<TrackCareer> careers = List.of(new TrackCareer("T015", 2, "은행원"), new TrackCareer("T016", 1, "은행원"));
        assertThat(CareerSuggester.suggest(careers, Map.of("T015", "기업·경제분석트랙", "T016", "경제금융투자트랙"),
                List.of("은행"), null)).extracting(Suggestion::unitId).containsExactly("T016");
    }
}
