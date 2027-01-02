package com.boogilog.api.roadmap.gened.dto;

/**
 * GET /general-education/courses 의 과목 하나.
 * area = 확인된 선필교 영역 코드 (없으면 null), areaCandidate = 확인 전 후보.
 * recommendable = 현재 공개 교육과정표에 있어 앞으로 추천해도 되는 과목.
 */
public record GeneralEducationCourseResponse(String code, String name, double credits, String category,
                                             String area, String areaName, String areaCandidate,
                                             String verification, boolean recommendable) {
}
