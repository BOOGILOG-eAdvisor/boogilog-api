package com.boogilog.api.roadmap.completion.dto;

import com.boogilog.api.roadmap.completion.CompletionStatus;
import com.boogilog.api.roadmap.completion.CourseCompletion;

/** 본인에게만 보여주는 이수 과목 (성적 포함) */
public record CourseCompletionResponse(Long id, String courseCode, String name, int academicYear, int semester,
                                       String category, double credits, String grade, CompletionStatus status,
                                       int attemptNo) {

    public static CourseCompletionResponse of(CourseCompletion c, double credits) {
        return new CourseCompletionResponse(c.getId(), c.getMatchCode(), c.getCourseNameSnapshot(),
                c.getAcademicYear(), c.getSemester(), c.getCompletionCategory(), credits, c.getGradeValue(),
                c.getCompletionStatus(), c.getAttemptNo());
    }
}
