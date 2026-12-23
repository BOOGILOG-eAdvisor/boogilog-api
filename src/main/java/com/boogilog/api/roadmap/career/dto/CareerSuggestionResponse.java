package com.boogilog.api.roadmap.career.dto;

import java.util.List;

public record CareerSuggestionResponse(List<Suggestion> suggestions, List<PopularCareerResponse> popular) {

    public record Suggestion(String career, String unitId, String unitName, int score, String reason) {
    }
}
