package com.isswu.backend.inspection;

import com.isswu.backend.code.TriggerCode;
import java.util.List;

/** 착용 후기 응답 (docs/api.md 1-7). 제안할 것이 없으면 빈 목록임. */
public record WearReviewResponse(List<ProfileSuggestion> profileSuggestions) {

    public record ProfileSuggestion(TriggerCode code, String label, String reason) {
    }
}
