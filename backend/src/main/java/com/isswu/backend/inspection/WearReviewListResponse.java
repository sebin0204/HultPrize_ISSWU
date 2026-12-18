package com.isswu.backend.inspection;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.isswu.backend.code.BodyPart;
import com.isswu.backend.code.TriggerCode;
import com.isswu.backend.code.WearFeeling;
import java.time.LocalDateTime;
import java.util.List;

/** 내 착용 기록 (docs/api.md 1-9). 후기를 남긴 시각의 최신순임. */
public record WearReviewListResponse(List<Entry> reviews) {

    public record Entry(
            long inspectionId,
            String productName,
            String imageUrl,
            WearFeeling feeling,
            List<TriggerCode> discomforts,
            String otherText,
            TriggerCode otherCode,
            List<BodyPart> bodyParts,
            String content,
            Integer rating,
            @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss") LocalDateTime createdAt,
            boolean shared,
            boolean shareable) {
    }
}
