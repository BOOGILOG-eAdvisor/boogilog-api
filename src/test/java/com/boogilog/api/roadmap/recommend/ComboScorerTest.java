package com.boogilog.api.roadmap.recommend;

import static com.boogilog.api.roadmap.Fixtures.curriculum;
import static org.assertj.core.api.Assertions.assertThat;

import com.boogilog.api.roadmap.graduation.TrackCurriculum;
import com.boogilog.api.roadmap.recommend.dto.TrackRecommendationResponse.Combination;
import com.boogilog.api.roadmap.recommend.dto.TrackRecommendationResponse.Combo;
import com.boogilog.api.roadmap.recommend.dto.TrackRecommendationResponse.TrackRef;
import com.boogilog.api.roadmap.recommend.dto.TrackRecommendationResponse.TrackScore;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ComboScorerTest {

    private static final Set<String> COMPUTER = Set.of("T035", "T036", "T038");

    private static TrackScore track(String id, String department, int score, String... courses) {
        return new TrackScore(id, id, department, score, List.of(), List.of(), 0, Arrays.asList(courses));
    }

    @Test
    @DisplayName("관심 분야 30 + 흥미유형 20 + 같은 진로 선배 30 + 들은 과목 20")
    void fourParts() {
        TrackCurriculum web = TrackCurriculum.of("T038", "웹공학트랙", List.of(
                curriculum("T038", "CTE0002", "웹프로그래밍기초", "전기", 1, 1),
                curriculum("T038", "V024999", "웹공학 캡스톤디자인", "전필", 4, 1)));
        var full = ComboScorer.score(new ComboScorer.Input(null, List.of("웹", "서버"), "IR", Map.of("T038", 1.0),
                Set.of("CTE0002")), List.of(web), TrackProfile.DEFAULTS, Map.of("T038", "컴퓨터공학부"));
        assertThat(full.get(0).score()).isEqualTo(100);

        // 관심 1/2 → 15, 흥미유형(웹공학 IR) 1/2 → 10, 선배 40% → 12, 과목 없음 ⇒ 37. "디자인"은 캡스톤디자인과 맞지 않는다
        var half = ComboScorer.score(new ComboScorer.Input(null, List.of("웹", "디자인"), "ia", Map.of("T038", 0.4),
                Set.of()), List.of(web), TrackProfile.DEFAULTS, Map.of("T038", "컴퓨터공학부"));
        assertThat(half.get(0)).isEqualTo(new TrackScore("T038", "웹공학트랙", "컴퓨터공학부", 37, List.of("웹"),
                List.of("I"), 40, List.of()));
    }

    @Test
    @DisplayName("조합 점수는 두 트랙 평균, 점수가 높은 쪽이 1트랙")
    void averageOfTwo() {
        List<Combo> combos = ComboScorer.combos(
                List.of(track("T030", "ICT디자인학부", 40), track("T038", "컴퓨터공학부", 70)), Set.of(), null);
        assertThat(combos).hasSize(1);
        assertThat(combos.get(0).score()).isEqualTo(55);
        assertThat(combos.get(0).track1().unitId()).isEqualTo("T038");
    }

    @Test
    @DisplayName("동점이면 들은 과목이 많은 순, 그다음 같은 학부 순")
    void ties() {
        List<Combo> byCourses = ComboScorer.combos(List.of(track("T035", "컴퓨터공학부", 50),
                track("T036", "컴퓨터공학부", 50), track("T030", "ICT디자인학부", 50, "게임그래픽기초")), Set.of(), null);
        assertThat(byCourses.get(2).track1().unitId()).isEqualTo("T035"); // 과목이 없는 T035+T036 이 마지막
        List<Combo> byDepartment = ComboScorer.combos(List.of(track("T030", "ICT디자인학부", 50),
                track("T036", "컴퓨터공학부", 50), track("T038", "컴퓨터공학부", 50)), Set.of(), null);
        assertThat(byDepartment.get(0).track1().unitId()).isEqualTo("T036");
        assertThat(byDepartment.get(0).track2().unitId()).isEqualTo("T038");
    }

    @Test
    @DisplayName("1트랙은 항상 입학 학과 트랙이고, 점수가 높은 다른 학부 트랙은 2트랙으로 나온다")
    void homeTrackFirst() {
        List<Combo> combos = ComboScorer.combos(List.of(track("T027", "ICT디자인학부", 90),
                track("T030", "ICT디자인학부", 95), track("T036", "컴퓨터공학부", 20),
                track("T038", "컴퓨터공학부", 30)), COMPUTER, "T038");
        assertThat(combos).allMatch(c -> COMPUTER.contains(c.track1().unitId()));
        assertThat(combos.get(0).track1().unitId()).isEqualTo("T038");
        assertThat(combos.get(0).track2().unitId()).isEqualTo("T030");
    }

    @Test
    @DisplayName("아무것도 안 맞으면 추천하지 않고, 후보가 하나뿐이면 2트랙은 비운다")
    void edges() {
        assertThat(ComboScorer.combos(List.of(track("T036", "a", 0), track("T038", "a", 0)), Set.of(), null)).isEmpty();
        assertThat(ComboScorer.combos(List.of(), Set.of(), null)).isEmpty();
        assertThat(ComboScorer.combos(List.of(track("T047", null, 20)), Set.of("T047"), "T047").get(0).track2()).isNull();
        // 0점 트랙을 억지로 2트랙에 넣지 않는다
        List<Combo> one = ComboScorer.combos(List.of(track("T003", "b", 0), track("T038", "a", 30)), Set.of(), null);
        assertThat(one).hasSize(1);
        assertThat(one.get(0).track1().unitId()).isEqualTo("T038");
        assertThat(one.get(0).track2()).isNull();
    }

    @Test
    @DisplayName("잘하는/되고 싶은 조합도 1트랙은 입학 학과 우선")
    void combinationHomeFirst() {
        TrackRef web = new TrackRef("T038", "웹공학트랙");
        TrackRef game = new TrackRef("T030", "게임그래픽디자인트랙");
        TrackRef movie = new TrackRef("T027", "영상·애니메이션디자인트랙");
        Combination swapped = TrackScorer.homeFirst(new Combination("COMBINE", game, web, ""), COMPUTER, web);
        assertThat(List.of(swapped.track1(), swapped.track2())).containsExactly(web, game);
        Combination inserted = TrackScorer.homeFirst(new Combination("SAME", game, movie, ""), COMPUTER, web);
        assertThat(List.of(inserted.track1(), inserted.track2())).containsExactly(web, game);
        Combination kept = new Combination("COMBINE", web, game, "그대로");
        assertThat(TrackScorer.homeFirst(kept, COMPUTER, web)).isSameAs(kept);
    }
}
