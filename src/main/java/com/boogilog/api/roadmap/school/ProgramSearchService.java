package com.boogilog.api.roadmap.school;

import com.boogilog.api.common.ApiException;
import com.boogilog.api.roadmap.school.dto.ProgramResponse;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 비교과 검색. 포인트가 "10~50" 같은 글자라서 DB가 아니라 여기서 거르고, 거른 다음에 페이지를 나눈다 (전체 350여 개) */
@Service
@RequiredArgsConstructor
public class ProgramSearchService {

    private final ExtracurricularProgramRepository programRepository;

    /** 조건을 비우면(null) 그 조건은 안 본다 */
    @Transactional(readOnly = true)
    public List<ProgramResponse> search(String keyword, String category, Integer minPoints, Integer maxPoints,
                                        DeliveryMode mode, int page, int size) {
        Pageable pageable = PageParams.of(page, size);
        if ((minPoints != null && minPoints < 0) || (maxPoints != null && maxPoints < 0)
                || (minPoints != null && maxPoints != null && minPoints > maxPoints)) {
            throw ApiException.invalid("포인트는 0 이상, minPoints는 maxPoints보다 크지 않게 적어 주세요");
        }
        return programRepository.search(PageParams.normalize(keyword), PageParams.normalize(category),
                        Pageable.unpaged()).stream()
                .filter(p -> mode == null || p.getDeliveryMode() == mode)
                .filter(p -> matchesPoints(p, minPoints, maxPoints))
                .skip(pageable.getOffset()).limit(pageable.getPageSize())
                .map(ProgramResponse::of).toList();
    }

    /** "10~40"처럼 범위면 가장 적게 받는 포인트(10)로 본다 (v2 시안과 같은 기준). 포인트를 못 읽으면 포인트 조건에서 빠진다 */
    private static boolean matchesPoints(ExtracurricularProgram program, Integer minPoints, Integer maxPoints) {
        if (minPoints == null && maxPoints == null) {
            return true;
        }
        return program.points()
                .filter(p -> minPoints == null || p.min() >= minPoints)
                .filter(p -> maxPoints == null || p.min() <= maxPoints)
                .isPresent();
    }
}
