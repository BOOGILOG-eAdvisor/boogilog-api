package com.boogilog.api.hompy.roomobject;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 미니룸에 놓이는 오브젝트 종류.
 */
@Getter
@RequiredArgsConstructor
public enum ObjectType {
    // 수업
    REPORT("레포트"),
    PENCIL_CASE("필통"),
    TABLET("아이패드"),
    // 해커톤
    LAPTOP("노트북"),
    COMPUTER("컴퓨터"),
    BOARD("칠판"),
    // 공모전
    TROPHY("트로피"),
    FRAME("액자");

    private final String label;
}
