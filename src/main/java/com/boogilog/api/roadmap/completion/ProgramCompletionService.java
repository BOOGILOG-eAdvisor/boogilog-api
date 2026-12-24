package com.boogilog.api.roadmap.completion;

import com.boogilog.api.common.ApiException;
import com.boogilog.api.roadmap.completion.dto.ProgramCompletionRequest;
import com.boogilog.api.roadmap.completion.dto.ProgramCompletionResponse;
import com.boogilog.api.roadmap.plan.RoadmapBlockRepository;
import com.boogilog.api.roadmap.school.ExtracurricularProgram;
import com.boogilog.api.roadmap.school.ExtracurricularProgramRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ProgramCompletionService {

    private final ProgramCompletionRepository completionRepository;
    private final ExtracurricularProgramRepository programRepository;
    private final RoadmapBlockRepository blockRepository;
    private final Clock clock;

    @Transactional(readOnly = true)
    public List<ProgramCompletionResponse> list(Long userId) {
        return completionRepository.findByUserIdOrderByAcademicYearAscSemesterAscIdAsc(userId).stream()
                .map(ProgramCompletionResponse::of).toList();
    }

    @Transactional
    public ProgramCompletionResponse add(Long userId, ProgramCompletionRequest req) {
        ExtracurricularProgram program = findProgram(req.programId());
        String name = program != null ? program.getProgramName() : req.name() == null ? "" : req.name().trim();
        if (name.isEmpty()) {
            throw ApiException.invalid("비교과를 고르거나 활동 이름을 적어 주세요");
        }
        BigDecimal points = req.points();
        if (points == null && program != null) {
            points = program.fixedPoints().orElse(null);
        }
        if (points == null) {
            throw ApiException.invalid(program != null && program.getPointsGuide() != null
                    ? "받은 포인트를 적어 주세요 (안내: " + program.getPointsGuide() + "P)" : "받은 포인트를 적어 주세요");
        }
        String programId = program == null ? null : program.getProgramId();
        boolean already = completionRepository
                .findByUserIdAndAcademicYearAndSemester(userId, req.academicYear(), req.semester()).stream()
                .anyMatch(p -> programId != null && programId.equals(p.getProgramId())
                        || name.equals(p.getProgramNameSnapshot()));
        if (already) {
            throw ApiException.invalid("같은 학기에 이미 추가한 비교과예요");
        }
        return ProgramCompletionResponse.of(completionRepository.save(ProgramCompletion.builder()
                .userId(userId).programId(programId).programNameSnapshot(name)
                .academicYear(req.academicYear()).semester(req.semester())
                .earnedPoints(points).completionDate(req.completionDate())
                .createdAt(LocalDateTime.now(clock)).build()));
    }

    @Transactional
    public void delete(Long userId, Long completionId) {
        ProgramCompletion completion = completionRepository.findById(completionId)
                .orElseThrow(() -> ApiException.notFound("COMPLETION_NOT_FOUND", "비교과 기록을 찾을 수 없어요"));
        if (!completion.getUserId().equals(userId)) {
            throw ApiException.forbidden("내가 추가한 비교과만 지울 수 있어요");
        }
        blockRepository.unlinkProgramCompletion(completionId);
        completionRepository.delete(completion);
    }

    private ExtracurricularProgram findProgram(String programId) {
        if (programId == null || programId.isBlank()) {
            return null;
        }
        return programRepository.findById(programId.trim().toUpperCase(Locale.ROOT))
                .orElseThrow(() -> ApiException.notFound("PROGRAM_NOT_FOUND", "비교과 프로그램을 찾을 수 없어요"));
    }
}
