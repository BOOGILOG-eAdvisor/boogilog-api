package com.boogilog.api.member.banner.dto;

import java.util.List;

/**
 * 메인 배너 한 장 (v2 시안 Main 슬라이드와 같은 모양).
 * - kind: CALENDAR / GOAL / COURSE / PROGRAM / QUESTION / START
 * - title: 줄바꿈(\n) 포함 제목, why: 왜 보여 주는지, cta·href: 버튼 글자와 이동 주소, dday: 오른쪽 위 작은 글자
 * - basis: 근거로 쓴 데이터 (화면 아래 작은 칩)
 */
public record BannerResponse(
        String kind,
        String title,
        String why,
        String cta,
        String href,
        String dday,
        List<String> basis
) {
}
