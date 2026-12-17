package com.isswu.backend.inspection;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.time.LocalDateTime;
import java.util.List;

/** 검사 기록 목록 (docs/api.md 1-5). 최신순임. */
public record InspectionListResponse(List<Entry> inspections) {

    public record Entry(
            long inspectionId,
            String productName,
            String imageUrl,
            int safeCount,
            int cautionCount,
            int unknownCount,
            boolean purchased,
            boolean wearReviewed,
            @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss") LocalDateTime createdAt) {
    }
}
