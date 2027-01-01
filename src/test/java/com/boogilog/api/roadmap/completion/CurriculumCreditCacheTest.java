package com.boogilog.api.roadmap.completion;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import com.boogilog.api.roadmap.school.CurriculumCourse;
import com.boogilog.api.roadmap.school.CurriculumCourseRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

class CurriculumCreditCacheTest {

    @Test
    void reusesSnapshotAndRefreshesAfterExpiry() {
        CurriculumCourseRepository repo = mock(CurriculumCourseRepository.class);
        Clock clock = mock(Clock.class);
        AtomicLong now = new AtomicLong(1000);

        when(clock.millis()).thenAnswer(i -> now.get());

        CurriculumCourse first = mock(CurriculumCourse.class);
        CurriculumCourse second = mock(CurriculumCourse.class);

        when(first.getCourseCode()).thenReturn("V001");
        when(first.getCredits()).thenReturn(BigDecimal.valueOf(3));
        when(second.getCourseCode()).thenReturn("V001");
        when(second.getCredits()).thenReturn(BigDecimal.valueOf(2));

        when(repo.findAll()).thenReturn(List.of(first), List.of(second));

        CourseCompletionService service =
                new CourseCompletionService(null, null, repo, null, clock);

        ReflectionTestUtils.setField(service, "curriculumCacheTtlMs", 60000L);

        assertEquals(3.0, service.curriculumCredits().get("V001"), 0.001);

        service.curriculumCredits().put("V001", 99.0);

        assertEquals(3.0, service.curriculumCredits().get("V001"), 0.001);
        verify(repo, times(1)).findAll();

        now.addAndGet(60001);

        assertEquals(2.0, service.curriculumCredits().get("V001"), 0.001);
        verify(repo, times(2)).findAll();
    }
}