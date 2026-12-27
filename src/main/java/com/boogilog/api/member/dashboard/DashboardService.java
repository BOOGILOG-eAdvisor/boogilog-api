package com.boogilog.api.member.dashboard;

import com.boogilog.api.common.ApiException;
import com.boogilog.api.member.dashboard.dto.DashboardResponse;
import com.boogilog.api.member.dashboard.dto.DashboardResponse.Academic;
import com.boogilog.api.member.dashboard.dto.DashboardResponse.ProgramAlert;
import com.boogilog.api.member.dashboard.dto.DashboardResponse.Programs;
import com.boogilog.api.member.me.MeService;
import com.boogilog.api.member.me.dto.MeResponse;
import com.boogilog.api.member.profile.MemberProfileRepository;
import com.boogilog.api.roadmap.graduation.AcademicSummaryService;
import com.boogilog.api.roadmap.graduation.dto.AcademicSummaryResponse;
import com.boogilog.api.roadmap.school.ExtracurricularProgram;
import com.boogilog.api.roadmap.school.ExtracurricularProgramRepository;
import com.boogilog.api.roadmap.school.dto.ProgramResponse;
import com.boogilog.api.roadmap.senior.SeniorService;
import com.boogilog.api.roadmap.senior.dto.SeniorResponse;
import com.boogilog.api.roadmap.student.StudentProfile;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

/**
 * 메인 화면 블록 모으기. 학업 현황·선배 추천은 예린 API(서비스)를 그대로 부른다.
 * 일부러 @Transactional을 붙이지 않았다: 블록 하나가 에러를 내도 나머지 블록은 정상으로 보여 주기 위해서
 * (한 트랜잭션으로 묶으면 안쪽 에러 하나로 전체가 롤백 처리된다).
 */
@Service
@RequiredArgsConstructor
public class DashboardService {

    private static final int PROGRAM_COUNT = 3;
    private static final int SENIOR_COUNT = 3;

    private final MeService meService;
    private final AcademicSummaryService academicSummaryService;
    private final SeniorService seniorService;
    private final ExtracurricularProgramRepository programRepository;
    private final MemberProfileRepository profileRepository;

    public DashboardResponse dashboard(Long userId) {
        List<String> notes = new ArrayList<>();
        MeResponse me = meService.me(userId);

        AcademicSummaryResponse summary = null;
        try {
            summary = academicSummaryService.summarize(userId);
        } catch (ApiException e) {
            notes.add("학업 현황: " + e.getMessage());
        }

        List<SeniorResponse> seniors = List.of();
        try {
            seniors = seniorService.recommend(userId, null, null, SENIOR_COUNT);
        } catch (ApiException e) {
            notes.add("선배 찾기: " + e.getMessage());
        }

        return new DashboardResponse(me, academic(summary), programs(userId, summary), seniors, notes);
    }

    private Academic academic(AcademicSummaryResponse s) {
        if (s == null) {
            return null;
        }
        return new Academic(s.track1(), s.track2(), s.requiredCredits(), s.earnedCredits(), s.remainingCredits(),
                s.gpa(), s.maxGpa(), s.missingRequiredCourses());
    }

    /** 관심사 키워드가 이름에 들어간 비교과 먼저, 모자라면 다른 비교과로 채운다 */
    private Programs programs(Long userId, AcademicSummaryResponse s) {
        Map<String, ProgramAlert> picked = new LinkedHashMap<>();
        for (String keyword : interests(userId)) {
            for (ExtracurricularProgram p : programRepository.search(normalize(keyword), "", PageRequest.of(0, PROGRAM_COUNT))) {
                picked.putIfAbsent(p.getProgramId(),
                        new ProgramAlert(ProgramResponse.of(p), "관심사 '" + keyword + "'와 관련된 비교과"));
            }
            if (picked.size() >= PROGRAM_COUNT) {
                break;
            }
        }
        if (picked.size() < PROGRAM_COUNT) {
            for (ExtracurricularProgram p : programRepository.search("", "", PageRequest.of(0, PROGRAM_COUNT * 2))) {
                if (picked.size() >= PROGRAM_COUNT) {
                    break;
                }
                picked.putIfAbsent(p.getProgramId(), new ProgramAlert(ProgramResponse.of(p), "이런 비교과도 있어요"));
            }
        }
        List<ProgramAlert> items = picked.values().stream().limit(PROGRAM_COUNT).toList();

        if (s == null) {
            return new Programs(0, null, null, items);
        }
        Double required = s.requiredExtracurricularPoints();
        Double remaining = (required == null) ? null : Math.max(0, required - s.recognizedTotal());
        return new Programs(s.recognizedTotal(), required, remaining, items);
    }

    private List<String> interests(Long userId) {
        String raw = profileRepository.findById(userId).map(StudentProfile::getInterests).orElse(null);
        if (raw == null || raw.isBlank()) {
            return List.of();
        }
        return Arrays.stream(raw.split(",")).map(String::trim).filter(k -> !k.isEmpty()).toList();
    }

    /** 비교과 검색과 같은 규칙: 띄어쓰기 없애고 소문자 */
    private static String normalize(String text) {
        return text.replaceAll("\\s+", "").toLowerCase(Locale.ROOT);
    }
}
