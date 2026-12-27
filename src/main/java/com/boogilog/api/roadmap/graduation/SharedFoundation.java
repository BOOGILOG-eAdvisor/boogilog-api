package com.boogilog.api.roadmap.graduation;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * 전공기초 과목이 같은 두 트랙. 한 과목은 한 트랙에만 세므로 한쪽 전공기초는 0학점인 것이 정상이다.
 * 전공기초만 면제이고, 각 트랙 전필 15·소계 39 와 전공 합계 78 은 그대로 채워야 한다. 학번·1·2트랙 순서 조건은 없다.
 *
 * 출처: 컴퓨터공학부 공지 "학점 및 졸업 관련 문의 답변 모음" https://hansung.ac.kr/bbs/CSE/1974/223781/artclView.do
 * 공지에 나온 조합만 넣는다. 다른 조합은 학교에서 확인되면 PAIRS 에 추가한다.
 */
public final class SharedFoundation {

    private static final String MOBILE_SOFTWARE = "T035";
    private static final String BIG_DATA = "T036";
    private static final String DIGITAL_CONTENTS_VR = "T037";
    private static final String WEB = "T038";

    private static final List<Set<String>> PAIRS = List.of(
            Set.of(MOBILE_SOFTWARE, BIG_DATA),
            Set.of(WEB, DIGITAL_CONTENTS_VR));

    private SharedFoundation() {
    }

    public static boolean appliesTo(List<TrackCurriculum> tracks) {
        return tracks.size() == 2 && PAIRS.contains(Set.copyOf(tracks.stream().map(TrackCurriculum::unitId).toList()));
    }

    /**
     * 전공기초를 0학점으로 둬도 되는 트랙의 순서(0 또는 1). 해당하는 조합이 아니면 비어 있다.
     * 전공기초를 덜 들은 쪽을 면제한다. 같으면 교육과정에 전공기초가 없는 쪽, 그래도 같으면 2트랙.
     */
    static Optional<Integer> exemptTrack(List<TrackCurriculum> tracks, List<Map<String, Double>> bucketEarned) {
        if (!appliesTo(tracks)) {
            return Optional.empty();
        }
        double first = bucketEarned.get(0).getOrDefault("전기", 0.0);
        double second = bucketEarned.get(1).getOrDefault("전기", 0.0);
        if (first != second) {
            return Optional.of(first < second ? 0 : 1);
        }
        return Optional.of(!hasFoundation(tracks.get(0)) && hasFoundation(tracks.get(1)) ? 0 : 1);
    }

    private static boolean hasFoundation(TrackCurriculum track) {
        return track.byCode().values().stream().anyMatch(c -> "전기".equals(c.getCompletionCategory()));
    }
}
