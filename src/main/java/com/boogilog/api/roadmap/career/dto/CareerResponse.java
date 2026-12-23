package com.boogilog.api.roadmap.career.dto;

/** priority 1 = 목표양성인력(먼저 보여줄 진로), 2 = 진출 분야 */
public record CareerResponse(String career, String unitId, String unitName, int priority) {
}
