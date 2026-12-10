package com.isswu.backend.inspection;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.isswu.backend.code.BodyPart;
import com.isswu.backend.code.WearFeedback;
import com.isswu.backend.common.json.StrictIntegerDeserializer;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * 착용 후기 요청 본문 (docs/api.md 1-7).
 *
 * @param feedbacks 같은 값은 한 번만 남김. COMFORTABLE은 단독이어야 함
 * @param bodyParts 보내지 않으면 빈 목록
 * @param memo 앞뒤 공백을 자르고 남는 글이 없으면 null임
 */
public record WearReviewRequest(
        @NotEmpty List<@NotNull WearFeedback> feedbacks,
        List<@NotNull BodyPart> bodyParts,
        @Size(max = 500) String memo,
        @Min(1) @Max(5) @JsonDeserialize(using = StrictIntegerDeserializer.class) Integer rating) {

    public WearReviewRequest {
        // null 항목은 검증에서 거절해야 하므로 List.copyOf를 쓰지 않음
        feedbacks = feedbacks == null ? null : feedbacks.stream().distinct().toList();
        bodyParts = bodyParts == null ? List.of() : bodyParts.stream().distinct().toList();
        memo = memo == null || memo.isBlank() ? null : memo.strip();
    }
}
