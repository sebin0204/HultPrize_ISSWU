package com.isswu.backend.inspection;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.isswu.backend.ai.AnalysisResult;
import com.isswu.backend.code.AxisCode;
import com.isswu.backend.code.BodyPart;
import com.isswu.backend.code.InspectionSource;
import com.isswu.backend.code.JudgeBasis;
import com.isswu.backend.code.TriggerCode;
import com.isswu.backend.code.Verdict;
import com.isswu.backend.code.WearFeeling;
import com.isswu.backend.crawl.ShopLinks;
import com.isswu.backend.inspection.InspectionResponse.Evidence;
import com.isswu.backend.inspection.InspectionResponse.Item;
import com.isswu.backend.inspection.InspectionResponse.Material;
import com.isswu.backend.inspection.InspectionResponse.Product;
import com.isswu.backend.inspection.InspectionResponse.Summary;
import com.isswu.backend.user.User;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

/** 분석·판정 결과를 저장 형태로, 저장된 검사를 응답 형태로 바꿈. */
@Component
class InspectionMapper {

    private final ObjectMapper objectMapper;

    InspectionMapper(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    Inspection toEntity(
            User user,
            InspectionSource source,
            String productName,
            String productUrl,
            String imageUrl,
            Integer reviewCount,
            AnalysisResult analysis,
            Judge.Result judged) {
        Map<AxisCode, Integer> axisScores = new EnumMap<>(AxisCode.class);
        for (AxisCode axis : AxisCode.values()) {
            axisScores.put(axis, analysis.axisScores().getOrDefault(axis, 0));
        }
        Inspection inspection = new Inspection(
                user,
                source,
                productName,
                productUrl,
                imageUrl,
                reviewCount,
                write(analysis.materials()),
                write(axisScores),
                judged.basis());
        judged.items().forEach(item ->
                inspection.addItem(item.code(), item.verdict(), write(item.evidences()), item.relatedAxis()));
        analysis.detected().forEach(detection ->
                inspection.addDetection(detection.code(), detection.source(), detection.evidence()));
        return inspection;
    }

    /** 응답에 담는 상품 소재 목록. */
    List<Material> toMaterials(Inspection inspection) {
        return read(inspection.getMaterialsJson(), new TypeReference<List<AnalysisResult.Material>>() {
                })
                .stream()
                .map(material -> new Material(material.code(), material.label(), material.percent()))
                .toList();
    }

    /**
     * @param review 이 검사에 남긴 착용 후기. 없으면 null
     * @param sharedReviews 이 상품의 공유 후기 칸. 캡처 검사면 null
     */
    InspectionResponse toResponse(
            Inspection inspection, WearReview review, SharedReviewResponses.ResultSection sharedReviews) {
        List<Material> materials = toMaterials(inspection);
        List<Item> items = inspection.getItems().stream()
                .map(item -> toItem(inspection, item, !materials.isEmpty()))
                .toList();
        int cautionCount = (int) items.stream().filter(item -> item.verdict() == Verdict.CAUTION).count();
        int unknownCount = (int) items.stream().filter(item -> item.verdict() == Verdict.UNKNOWN).count();

        return new InspectionResponse(
                inspection.getId(),
                inspection.getSource(),
                inspection.getCreatedAt(),
                new Product(
                        inspection.getProductName(),
                        inspection.getProductUrl(),
                        inspection.getImageUrl(),
                        ShopLinks.shopName(inspection.getProductUrl()),
                        materials),
                new Summary(
                        inspection.getBasis(),
                        items.size() - cautionCount - unknownCount,
                        cautionCount,
                        unknownCount,
                        inspection.getReviewCount()),
                items,
                read(inspection.getAxisScoresJson(), new TypeReference<EnumMap<AxisCode, Integer>>() {
                }),
                highlightAxes(inspection.getBasis(), items),
                inspection.isPurchased(),
                review == null ? null : toReview(review),
                sharedReviews);
    }

    InspectionListResponse.Entry toListEntry(Inspection inspection, boolean wearReviewed) {
        int cautionCount = (int) inspection.getItems().stream()
                .filter(item -> item.getVerdict() == Verdict.CAUTION)
                .count();
        int unknownCount = (int) inspection.getItems().stream()
                .filter(item -> item.getVerdict() == Verdict.UNKNOWN)
                .count();
        return new InspectionListResponse.Entry(
                inspection.getId(),
                inspection.getProductName(),
                inspection.getImageUrl(),
                inspection.getItems().size() - cautionCount - unknownCount,
                cautionCount,
                unknownCount,
                inspection.isPurchased(),
                wearReviewed,
                inspection.getCreatedAt());
    }

    WearReviewListResponse.Entry toReviewEntry(WearReview review) {
        Inspection inspection = review.getInspection();
        InspectionResponse.Review values = toReview(review);
        return new WearReviewListResponse.Entry(
                inspection.getId(),
                inspection.getProductName(),
                inspection.getImageUrl(),
                values.feeling(),
                values.discomforts(),
                values.otherText(),
                values.otherCode(),
                values.bodyParts(),
                values.content(),
                values.rating(),
                values.createdAt(),
                values.shared(),
                values.shareable());
    }

    /** 로그인 사용자의 링크 검사면 공유를 켤 수 있음. */
    private static boolean isShareable(Inspection inspection) {
        return inspection.getSource() == InspectionSource.URL && inspection.getUser().isRegistered();
    }

    private InspectionResponse.Review toReview(WearReview review) {
        return new InspectionResponse.Review(
                review.getFeeling(),
                read(review.getDiscomfortsJson(), new TypeReference<List<TriggerCode>>() {
                }),
                review.getOtherText(),
                review.getOtherCode(),
                read(review.getBodyPartsJson(), new TypeReference<List<BodyPart>>() {
                }),
                review.getContent(),
                review.getRating(),
                review.getCreatedAt(),
                review.isShared(),
                isShareable(review.getInspection()));
    }

    /** 프로필 항목의 축만 모음. 관련 주의로 추가한 항목은 빼고, DEFAULT이면 빈 목록. */
    private List<AxisCode> highlightAxes(JudgeBasis basis, List<Item> items) {
        if (basis == JudgeBasis.DEFAULT) {
            return List.of();
        }
        return Judge.highlightAxes(items.stream()
                .filter(item -> item.relatedAxis() == null)
                .map(item -> TriggerCode.valueOf(item.code()))
                .toList());
    }

    private Item toItem(Inspection inspection, InspectionItem item, boolean hasMaterials) {
        String label = switch (inspection.getBasis()) {
            case PROFILE -> TriggerCode.valueOf(item.getCode()).label();
            case DEFAULT -> AxisCode.valueOf(item.getCode()).label();
        };
        List<Evidence> evidences = read(item.getEvidencesJson(), new TypeReference<List<Evidence>>() {
        });
        String note = SafeNotes.of(
                inspection.getBasis(), inspection.getSource(), item.getVerdict(), item.getCode(), hasMaterials);
        return new Item(item.getCode(), label, item.getVerdict(), evidences, note, item.getRelatedAxis());
    }

    private String write(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("검사 결과를 JSON으로 바꾸지 못함", e);
        }
    }

    <T> T read(String json, TypeReference<T> type) {
        try {
            return objectMapper.readValue(json, type);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("저장된 검사 JSON을 읽지 못함", e);
        }
    }
}
