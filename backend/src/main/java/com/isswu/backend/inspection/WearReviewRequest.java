package com.isswu.backend.inspection;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.isswu.backend.code.BodyPart;
import com.isswu.backend.code.TriggerCode;
import com.isswu.backend.code.WearFeeling;
import com.isswu.backend.common.json.StrictIntegerDeserializer;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * 착용 후기 요청 본문 (docs/api.md 1-7).
 *
 * @param discomforts 불편 항목. 같은 값은 한 번만 남기고, 보내지 않으면 빈 목록
 * @param otherText 직접 입력. 앞뒤 공백을 자르고 남는 글이 없으면 null임
 * @param bodyParts 보내지 않으면 빈 목록
 * @param content 후기 글. 앞뒤 공백을 자르고 남는 글이 없으면 null임. 공유하면 다른 사람에게 보임
 * @param shared 다른 사용자에게 공유할지 (F-25)
 */
public record WearReviewRequest(
        @NotNull WearFeeling feeling,
        List<@NotNull TriggerCode> discomforts,
        @Size(max = 100) String otherText,
        List<@NotNull BodyPart> bodyParts,
        @Size(max = 500) String content,
        @Min(1) @Max(5) @JsonDeserialize(using = StrictIntegerDeserializer.class) Integer rating,
        Boolean shared) {

    /** 공유를 켜겠다고 했는지. 안 보내면 false. */
    boolean wantsShare() {
        return Boolean.TRUE.equals(shared);
    }

    public WearReviewRequest {
        // null 항목은 검증에서 거절해야 하므로 List.copyOf를 쓰지 않음
        discomforts = discomforts == null ? List.of() : discomforts.stream().distinct().toList();
        otherText = otherText == null || otherText.isBlank() ? null : otherText.strip();
        bodyParts = bodyParts == null ? List.of() : bodyParts.stream().distinct().toList();
        content = content == null || content.isBlank() ? null : content.strip();
    }
}
