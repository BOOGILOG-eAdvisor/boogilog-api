package com.boogilog.api.roadmap.recommend;

import java.util.List;
import java.util.Map;

/**
 * 트랙별 "어떤 진로·관심사와 맞는지" 키워드. 진로 기반 추천 점수에 쓴다.
 * 학교 자료에 이런 표가 없어서 직접 정한 값이라, 트랙이 늘어나면 여기에 한 줄씩 추가하면 된다.
 * (나중에 DB 테이블이나 설정 파일로 옮겨도 됨)
 */
public record TrackProfile(String unitId, List<String> careers, List<String> keywords) {

    public static final Map<String, TrackProfile> DEFAULTS = Map.of(
            "T038", new TrackProfile("T038",
                    List.of("백엔드 개발자", "프론트엔드 개발자", "풀스택 개발자", "웹 개발자", "서버 개발자"),
                    List.of("웹", "서버", "백엔드", "프론트", "풀스택", "클라우드", "데이터베이스", "개발", "코딩",
                            "프로그래밍", "서비스", "앱", "spring", "react")),
            "T036", new TrackProfile("T036",
                    List.of("데이터 분석가", "데이터 엔지니어", "데이터 사이언티스트", "AI 엔지니어", "머신러닝 엔지니어"),
                    List.of("데이터", "빅데이터", "분석", "통계", "인공지능", "ai", "머신러닝", "딥러닝", "파이썬",
                            "수학", "코딩", "프로그래밍")),
            "T030", new TrackProfile("T030",
                    List.of("게임 그래픽 디자이너", "게임 원화가", "콘셉트 아티스트", "3D 모델러", "캐릭터 디자이너",
                            "애니메이터"),
                    List.of("게임", "그림", "그래픽", "캐릭터", "일러스트", "드로잉", "3d", "애니메이션", "디자인",
                            "아트", "콘셉트", "웹툰")));
}
