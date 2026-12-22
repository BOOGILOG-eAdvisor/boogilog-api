package com.boogilog.api.roadmap.career;

/** 트랙가이드북에 적힌 진로 하나. priority 1 = 목표양성인력, 2 = 진출 분야 */
public record TrackCareer(String unitId, int priority, String career) {

    public static final int TARGET_JOB = 1;
}
