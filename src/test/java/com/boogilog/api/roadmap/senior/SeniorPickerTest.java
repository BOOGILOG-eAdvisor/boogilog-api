package com.boogilog.api.roadmap.senior;

import static org.assertj.core.api.Assertions.assertThat;

import com.boogilog.api.roadmap.senior.SeniorPicker.Candidate;
import com.boogilog.api.roadmap.senior.SeniorPicker.Match;
import com.boogilog.api.roadmap.senior.SeniorPicker.Pick;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class SeniorPickerTest {

    @Test
    @DisplayName("인기가 많아도 진로가 비슷한 선배가 먼저. '개발자'만 같은 건 약하게 본다")
    void careerFirst() {
        List<Pick> picks = SeniorPicker.pick(List.of(
                new Candidate(1L, 1, "게임 원화가", null, "그림", 99, 999),
                new Candidate(2L, 2, "프론트엔드 개발자", null, "React", 50, 0),
                new Candidate(3L, 1, "백엔드 개발자", null, "Spring", 0, 0),
                new Candidate(4L, 1, "풀스택", null, "서버", 0, 0)), "백엔드 개발자", "서버, 데이터", 3);
        assertThat(picks.stream().map(Pick::userId)).containsExactly(3L, 2L, 4L);
        assertThat(picks.stream().map(Pick::match)).containsExactly(Match.SAME_CAREER, Match.SIMILAR_CAREER,
                Match.SIMILAR_CAREER);
        assertThat(picks.get(0).matchedWords()).containsExactly("백엔드", "개발자");
        assertThat(picks.get(2).matchedWords()).containsExactly("서버");
    }

    @Test
    @DisplayName("진로를 모르면 트랙만 같은 선배를 좋아요 → 방문 순으로")
    void noCareer() {
        List<Pick> picks = SeniorPicker.pick(List.of(
                new Candidate(1L, 1, null, null, null, 9, 9), new Candidate(2L, 2, "PD", null, null, 0, 0),
                new Candidate(3L, 1, "PD", null, null, 9, 10), new Candidate(4L, 1, "PD", null, null, 1, 0)), null, null, 3);
        assertThat(picks.stream().map(Pick::userId)).containsExactly(3L, 1L, 4L);
        assertThat(picks).allMatch(p -> p.match() == Match.SAME_TRACK && p.matchedWords().isEmpty());
    }
}
