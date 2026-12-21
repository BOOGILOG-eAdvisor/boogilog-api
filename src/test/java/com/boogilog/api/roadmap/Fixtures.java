package com.boogilog.api.roadmap;

import com.boogilog.api.roadmap.completion.CompletionStatus;
import com.boogilog.api.roadmap.completion.CourseCompletion;
import com.boogilog.api.roadmap.completion.ProgramCompletion;
import com.boogilog.api.roadmap.school.CurriculumCourse;
import java.lang.reflect.Constructor;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.test.util.ReflectionTestUtils;

/** 테스트용 가짜 데이터 만들기 */
public final class Fixtures {

    private static final AtomicInteger ROW = new AtomicInteger();

    private Fixtures() {
    }

    public static CurriculumCourse curriculum(String unitId, String code, String name, String category, int year,
                                              int semester) {
        CurriculumCourse c = newInstance(CurriculumCourse.class);
        ReflectionTestUtils.setField(c, "sourceRow", ROW.incrementAndGet());
        ReflectionTestUtils.setField(c, "academicUnitId", unitId);
        ReflectionTestUtils.setField(c, "reportedCourseCode", code);
        ReflectionTestUtils.setField(c, "catalogCourseCode", code);
        ReflectionTestUtils.setField(c, "reportedCourseName", name);
        ReflectionTestUtils.setField(c, "completionCategory", category);
        ReflectionTestUtils.setField(c, "credits", BigDecimal.valueOf(3));
        ReflectionTestUtils.setField(c, "recommendedYear", year);
        ReflectionTestUtils.setField(c, "recommendedSemester", semester);
        return c;
    }

    public static CourseCompletion completed(String code, String category, String grade, int year, int semester,
                                             int attempt) {
        return CourseCompletion.builder().userId(1L).courseCode(code).reportedCourseCode(code)
                .courseNameSnapshot(code).academicYear(year).semester(semester).completionCategory(category)
                .earnedCredits(BigDecimal.valueOf(3)).gradeValue(grade).completionStatus(CompletionStatus.COMPLETED)
                .attemptNo(attempt).createdAt(LocalDateTime.now()).build();
    }

    public static CourseCompletion completed(String code, String category, String grade) {
        return completed(code, category, grade, 2025, 1, 1);
    }

    public static CourseCompletion inProgress(String code, String category) {
        return inProgress(code, category, 2026, 2);
    }

    public static CourseCompletion inProgress(String code, String category, int year, int semester) {
        return CourseCompletion.builder().userId(1L).courseCode(code).reportedCourseCode(code)
                .courseNameSnapshot(code).academicYear(year).semester(semester).completionCategory(category)
                .completionStatus(CompletionStatus.IN_PROGRESS).createdAt(LocalDateTime.now()).build();
    }

    public static ProgramCompletion program(int year, int semester, double points) {
        ProgramCompletion p = newInstance(ProgramCompletion.class);
        ReflectionTestUtils.setField(p, "academicYear", year);
        ReflectionTestUtils.setField(p, "semester", semester);
        ReflectionTestUtils.setField(p, "earnedPoints", BigDecimal.valueOf(points));
        return p;
    }

    private static <T> T newInstance(Class<T> type) {
        try {
            Constructor<T> ctor = type.getDeclaredConstructor();
            ctor.setAccessible(true);
            return ctor.newInstance();
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
