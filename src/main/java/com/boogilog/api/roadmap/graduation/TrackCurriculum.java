package com.boogilog.api.roadmap.graduation;

import com.boogilog.api.roadmap.school.CurriculumCourse;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 트랙 하나의 교육과정 (과목코드로 바로 찾을 수 있게 묶음) */
public record TrackCurriculum(String unitId, String name, Map<String, CurriculumCourse> byCode) {

    public static TrackCurriculum of(String unitId, String name, List<CurriculumCourse> courses) {
        Map<String, CurriculumCourse> map = new LinkedHashMap<>();
        // 같은 과목이 1-1, 1-2 둘 다 있으면 앞의 것(이른 학기)을 쓴다
        courses.forEach(c -> map.putIfAbsent(c.getCourseCode(), c));
        return new TrackCurriculum(unitId, name, map);
    }

    public boolean contains(String code) {
        return byCode.containsKey(code);
    }

    public String categoryOf(String code) {
        return byCode.get(code).getCompletionCategory();
    }
}
