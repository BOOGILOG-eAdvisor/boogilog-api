package com.boogilog.api.roadmap.school.dto;

import com.boogilog.api.roadmap.school.CurriculumCourse;
import java.math.BigDecimal;

public record CurriculumCourseResponse(String courseCode, String name, int year, int semester, String category,
                                       BigDecimal credits) {

    public static CurriculumCourseResponse of(CurriculumCourse c) {
        return new CurriculumCourseResponse(c.getCourseCode(), c.getReportedCourseName(), c.getRecommendedYear(),
                c.getRecommendedSemester(), c.getCompletionCategory(), c.getCredits());
    }
}
