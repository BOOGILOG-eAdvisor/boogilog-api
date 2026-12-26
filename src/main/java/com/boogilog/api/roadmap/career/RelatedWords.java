package com.boogilog.api.roadmap.career;

import java.util.List;
import java.util.Map;

/**
 * 학생이 고르는 쉬운 키워드 → 트랙가이드북 진로 이름에 나오는 비슷한 말.
 * 학교 자료에 없는 표라서 직접 정한 값이다. "서버"를 골랐는데 "백엔드 개발자"가 안 나오는 일을 막는 용도이고,
 * 이 말로 맞은 진로는 이름에 키워드가 그대로 있는 진로보다 점수가 낮다. 키워드가 늘면 한 줄씩 추가하면 된다.
 */
public final class RelatedWords {

    private static final Map<String, List<String>> WORDS = Map.ofEntries(
            // IT
            Map.entry("웹", List.of("풀스택", "프론트엔드", "백엔드")),
            Map.entry("서버", List.of("백엔드", "풀스택", "클라우드", "시스템 운영", "시스템 관리")),
            Map.entry("백엔드", List.of("풀스택", "back-end", "데이터베이스")),
            Map.entry("프론트엔드", List.of("풀스택", "front-end")),
            Map.entry("코딩", List.of("개발자", "소프트웨어", "풀스택")),
            Map.entry("프로그래밍", List.of("개발자", "소프트웨어", "풀스택")),
            Map.entry("앱", List.of("모바일", "어플리케이션")),
            Map.entry("데이터", List.of("인텔리전스", "통계")),
            Map.entry("인공지능", List.of("ai", "머신러닝", "데이터사이언")),
            Map.entry("ai", List.of("인공지능", "머신러닝", "데이터사이언")),
            Map.entry("보안", List.of("정보보호")),
            Map.entry("로봇", List.of("자율주행", "자동화")),
            Map.entry("자동차", List.of("자율주행", "모빌리티", "전동화")),
            // 디자인·콘텐츠
            Map.entry("그림", List.of("일러스트", "콘셉트", "화가", "캐릭터", "웹툰")),
            Map.entry("웹툰", List.of("일러스트", "스토리", "만화")),
            Map.entry("영상", List.of("영화", "모션", "vfx", "방송")),
            Map.entry("3d", List.of("모델러", "vfx", "가상현실")),
            Map.entry("vr", List.of("가상현실", "증강현실", "확장현실", "메타버스", "실감형")),
            Map.entry("옷", List.of("패션", "의상")),
            Map.entry("화장", List.of("메이크업", "뷰티")),
            Map.entry("전시", List.of("큐레이터", "학예")),
            Map.entry("글쓰기", List.of("작가", "카피라이터", "에디터", "기자")),
            Map.entry("춤", List.of("무용", "안무")),
            // 인문·사회
            Map.entry("역사", List.of("문화재", "문화유산", "학예", "기록물")),
            Map.entry("영어", List.of("번역", "통역", "해외")),
            Map.entry("교육", List.of("교사", "교원", "강사", "교수")),
            Map.entry("책", List.of("독서", "사서", "출판", "북큐레이터")),
            Map.entry("투자", List.of("펀드", "애널리스트", "금융", "트레이더")),
            Map.entry("돈", List.of("금융", "회계", "재무", "투자")),
            Map.entry("광고", List.of("마케팅", "마케터", "홍보", "카피라이터")),
            Map.entry("마케팅", List.of("마케터", "홍보", "브랜드")),
            Map.entry("무역", List.of("해외영업", "관세사", "물류")),
            Map.entry("법", List.of("정책", "행정")),
            Map.entry("공무원", List.of("행정", "공공")),
            Map.entry("창업", List.of("스타트업", "창업가", "벤처")),
            Map.entry("요리", List.of("조리", "외식", "쉐프")));

    private RelatedWords() {
    }

    /** keyword 는 공백 없는 소문자 */
    public static List<String> of(String keyword) {
        return WORDS.getOrDefault(keyword, List.of());
    }
}
