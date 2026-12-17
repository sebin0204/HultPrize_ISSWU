package com.isswu.backend.inspection;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.isswu.backend.code.AxisCode;
import com.isswu.backend.code.BodyPart;
import com.isswu.backend.code.EvidenceSource;
import com.isswu.backend.code.InspectionSource;
import com.isswu.backend.code.JudgeBasis;
import com.isswu.backend.code.TriggerCode;
import com.isswu.backend.code.Verdict;
import com.isswu.backend.code.WearFeeling;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** 검사 결과 객체 (docs/api.md 1-4). */
public record InspectionResponse(
        long inspectionId,
        InspectionSource source,
        @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss") LocalDateTime createdAt,
        Product product,
        Summary summary,
        List<Item> items,
        Map<AxisCode, Integer> axisScores,
        List<AxisCode> highlightAxes,
        boolean purchased,
        Review wearReview,
        SharedReviewResponses.ResultSection sharedReviews) {

    public record Product(String name, String url, String imageUrl, String shopName, List<Material> materials) {
    }

    /** codes.md에 없는 소재는 {@code code}가, 비율을 모르는 소재는 {@code percent}가 null임. */
    public record Material(TriggerCode code, String label, Integer percent) {
    }

    public record Summary(JudgeBasis basis, int safeCount, int cautionCount, int unknownCount, Integer reviewCount) {
    }

    /**
     * {@code code}는 basis가 PROFILE이면 TriggerCode, DEFAULT이면 AxisCode임. {@code note}는 근거 원문이 아닌 안내 문구라
     * evidences와 따로 둠. {@code relatedAxis}는 내 기준 축 때문에 추가한 항목의 축이고 그 외에는 null임.
     */
    public record Item(
            String code, String label, Verdict verdict, List<Evidence> evidences, String note, AxisCode relatedAxis) {
    }

    /** 이 검사에 남긴 착용 후기 (F-17). */
    public record Review(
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

    public record Evidence(EvidenceSource source, String text) {
    }
}
