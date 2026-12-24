package com.boogilog.api.roadmap.school.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * 과목 검색 결과.
 * category·credits 는 확실할 때만 준다. 트랙마다 이수구분이 다르거나 교육과정 자료가 없으면 null.
 * offeredSemesters 는 실제로 열린 기록("2026-1")이고, 앞으로도 열린다는 보장은 아님.
 */
public record CourseResponse(String courseCode, String name, String category, BigDecimal credits,
                             List<String> offeredSemesters, List<Track> tracks) {

    /** 이 과목이 교육과정에 있는 트랙과 그 트랙에서의 이수구분·권장 학년·학기 */
    public record Track(String unitId, String name, String category, int year, int semester) {
    }
}
