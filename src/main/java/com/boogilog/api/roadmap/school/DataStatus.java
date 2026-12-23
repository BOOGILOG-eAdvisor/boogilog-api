package com.boogilog.api.roadmap.school;

/** 이 트랙의 교육과정 자료가 있는지. UNSUPPORTED 면 화면에서 "준비 중"으로 안내한다 */
public enum DataStatus {
    SUPPORTED, UNSUPPORTED;

    public static DataStatus of(boolean hasCurriculum) {
        return hasCurriculum ? SUPPORTED : UNSUPPORTED;
    }
}
