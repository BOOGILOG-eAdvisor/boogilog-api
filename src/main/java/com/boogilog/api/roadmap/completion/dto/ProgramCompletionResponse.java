package com.boogilog.api.roadmap.completion.dto;

import com.boogilog.api.roadmap.completion.ProgramCompletion;
import java.time.LocalDate;

/** 내 비교과 기록. points 는 실제로 받은 포인트 (학기 200P 인정·이월 계산은 /me/academic-summary) */
public record ProgramCompletionResponse(Long id, String programId, String name, int academicYear, int semester,
                                        double points, LocalDate completionDate) {

    public static ProgramCompletionResponse of(ProgramCompletion p) {
        return new ProgramCompletionResponse(p.getId(), p.getProgramId(), p.getProgramNameSnapshot(),
                p.getAcademicYear(), p.getSemester(), p.getEarnedPoints().doubleValue(), p.getCompletionDate());
    }
}
