package com.boogilog.api.roadmap.recommend;

import static com.boogilog.api.roadmap.Fixtures.curriculum;
import static org.assertj.core.api.Assertions.assertThat;

import com.boogilog.api.roadmap.graduation.TrackCurriculum;
import com.boogilog.api.roadmap.recommend.TrackScorer.GradedCourse;
import com.boogilog.api.roadmap.recommend.dto.TrackRecommendationResponse.Item;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class TrackScorerTest {

    private final TrackCurriculum web = TrackCurriculum.of("T038", "웹공학트랙", List.of(
            curriculum("T038", "CTE0002", "웹프로그래밍기초", "전기", 1, 1),
            curriculum("T038", "M020040", "논리적 사고와 프로그래밍", "전선", 1, 1)));
    private final TrackCurriculum data = TrackCurriculum.of("T036", "빅데이터트랙", List.of(
            curriculum("T036", "CTE0001", "컴퓨터프로그래밍", "전기", 1, 1)));
    private final TrackCurriculum game = TrackCurriculum.of("T030", "게임그래픽디자인트랙", List.of(
            curriculum("T030", "CTA0012", "게임그래픽기초", "전기", 1, 1),
            curriculum("T030", "T027005", "게임캐릭터콘셉트아트", "전필", 2, 2)));
    private final List<TrackCurriculum> all = List.of(web, data, game);

    @Test
    @DisplayName("성적기반 점수는 관련과목 가중평균 80점과 이수량 20점")
    void gradeScoreIsWeightedAverageAndCoverage() {
        List<Item> items = TrackScorer.byGrades(List.of(
                new GradedCourse("CTE0002", "웹프로그래밍기초", "A+", 3),
                new GradedCourse("M020040", "논리적 사고와 프로그래밍", "B+", 3),
                new GradedCourse("GEN0925", "사고와 표현", "A+", 3)), all);

        // 가중평균 = (4.5×4.5 + 3.5×3) / 7.5 = 4.1 → 80×4.1/4.5 = 72.9, 이수량 6/12 → 10 ⇒ 83
        assertThat(items).containsExactly(
                new Item("T038", "웹공학트랙", 83, "웹프로그래밍기초 A+ 등 관련 과목 2개 평균 A0"));
    }

    @Test
    @DisplayName("진로기반 점수는 희망진로 검사직업 관심사 비율")
    void careerScoreIsRatioOfMatches() {
        List<Item> items = TrackScorer.byCareer("게임·그래픽", List.of("게임", "그림", "코딩"),
                List.of("게임 그래픽 디자이너"), all, TrackProfile.DEFAULTS);

        // 게임그래픽: 진로 2/2 → 40, 직업 1/1 → 30, 관심사 1/3 → 10 ⇒ 80
        assertThat(items.get(0)).isEqualTo(new Item("T030", "게임그래픽디자인트랙", 80,
                "관심사 게임과 교육과정(게임그래픽기초) 일치, 희망 진로 게임·그래픽과 맞는 트랙"));
        assertThat(items).extracting(Item::unitId).containsExactly("T030");
    }

    @Test
    @DisplayName("입력한 항목만으로 비율을 낸다")
    void onlyProvidedInputsCount() {
        List<Item> items = TrackScorer.byCareer(null, List.of("데이터"), null, all, TrackProfile.DEFAULTS);
        assertThat(items).extracting(Item::unitId, Item::score).containsExactly(
                org.assertj.core.groups.Tuple.tuple("T036", 100));
    }

    @Test
    @DisplayName("한글자 키워드는 정확히 같을때만 일치")
    void singleCharKeywordNeedsExactMatch() {
        assertThat(TrackScorer.matchesAny("웹툰", List.of("웹"))).isFalse();
        assertThat(TrackScorer.matchesAny("웹", List.of("웹"))).isTrue();
        assertThat(TrackScorer.matchesAny("프론트엔드", List.of("프론트"))).isTrue();
    }

    @Test
    @DisplayName("잘하는 트랙과 되고싶은 트랙이 다르면 조합 제안")
    void suggestsCombinationWhenDifferent() {
        var c = TrackScorer.combine(
                List.of(new Item("T038", "웹공학트랙", 83, "")),
                List.of(new Item("T030", "게임그래픽디자인트랙", 90, "")));
        assertThat(c.type()).isEqualTo("COMBINE");
        assertThat(c.track1().unitId()).isEqualTo("T030");
        assertThat(c.track2().unitId()).isEqualTo("T038");
        assertThat(c.message()).isEqualTo("되고 싶은 게임그래픽디자인트랙을 1트랙, 잘하는 웹공학트랙을 2트랙으로 조합해 보세요");
    }

    @Test
    @DisplayName("같으면 그 트랙과 평균점수가 높은 다른 트랙")
    void sameTopTrackPicksBestOtherAsSecond() {
        var c = TrackScorer.combine(
                List.of(new Item("T038", "웹공학트랙", 83, ""), new Item("T036", "빅데이터트랙", 70, "")),
                List.of(new Item("T038", "웹공학트랙", 90, ""), new Item("T030", "게임그래픽디자인트랙", 20, "")));
        assertThat(c.type()).isEqualTo("SAME");
        assertThat(c.track1().unitId()).isEqualTo("T038");
        assertThat(c.track2().unitId()).isEqualTo("T036");
    }

    @Test
    @DisplayName("성적 공동 1등 안에 되고싶은 트랙이 있으면 같은 트랙으로 본다")
    void tiedGradesPreferWantedTrack() {
        var c = TrackScorer.combine(
                List.of(new Item("T035", "모바일소프트웨어트랙", 85, ""), new Item("T036", "빅데이터트랙", 85, "")),
                List.of(new Item("T036", "빅데이터트랙", 100, "")));
        assertThat(c.type()).isEqualTo("SAME");
        assertThat(c.track1().unitId()).isEqualTo("T036");
        assertThat(c.track2().unitId()).isEqualTo("T035");
    }

    @Test
    @DisplayName("성적이 없으면 진로만으로")
    void careerOnlyWithoutGrades() {
        var c = TrackScorer.combine(List.of(), List.of(new Item("T030", "게임그래픽디자인트랙", 90, "")));
        assertThat(c.type()).isEqualTo("CAREER_ONLY");
        assertThat(TrackScorer.combine(List.of(), List.of()).type()).isEqualTo("NONE");
    }
}
