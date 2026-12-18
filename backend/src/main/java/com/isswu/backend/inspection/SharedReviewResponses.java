package com.isswu.backend.inspection;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.isswu.backend.code.BodyPart;
import com.isswu.backend.code.GarmentType;
import com.isswu.backend.code.TriggerCode;
import com.isswu.backend.code.WearFeeling;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 공유 후기 응답 (docs/api.md 1-10, 1-11, 1-4). 다른 사용자에게 보이므로 여기 적힌 값만 내보냄.
 * 후기 글({@code content})은 공유하기로 한 글이라 담고, 직접 입력, 이메일, 감각 프로필, 작성자의 검사 ID는 담지 않음.
 */
public final class SharedReviewResponses {

    private SharedReviewResponses() {
    }

    public record Card(
            long reviewId,
            String nickname,
            boolean mine,
            boolean similarSense,
            Integer rating,
            WearFeeling feeling,
            List<TriggerCode> discomforts,
            TriggerCode otherCode,
            List<BodyPart> bodyParts,
            String content,
            @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss") LocalDateTime createdAt,
            Product product) {
    }

    /** {@code url}은 사용자가 넣은 링크가 아니라 쇼핑몰과 상품 번호로 만든 기본 링크임. */
    public record Product(
            String shop,
            long productId,
            String name,
            String url,
            String imageUrl,
            GarmentType garmentType,
            List<InspectionResponse.Material> materials) {
    }

    public record DiscomfortCount(TriggerCode code, int count) {
    }

    /** {@code similarCount}는 나와 비슷한 감각을 쓸 수 없으면 null임. */
    public record Summary(
            int totalCount,
            int comfortableCount,
            int uncomfortableCount,
            List<DiscomfortCount> topDiscomforts,
            Integer similarCount) {
    }

    public record ReviewPage(
            int totalCount, int page, boolean hasNext, boolean similarAvailable, List<Card> reviews) {
    }

    public record ProductReviews(
            Summary summary, int page, boolean hasNext, boolean similarAvailable, List<Card> reviews) {
    }

    /** 검사 결과지의 후기 요약. 목록은 1-11로 불러옴. */
    public record ResultSection(
            String shop,
            long productId,
            int totalCount,
            int comfortableCount,
            int uncomfortableCount,
            List<DiscomfortCount> topDiscomforts,
            Integer similarCount) {
    }
}
