package com.isswu.backend.profile;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.isswu.backend.code.TriggerCode;
import com.isswu.backend.common.json.StrictIntegerDeserializer;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * 프로필 요청·응답 본문 (docs/api.md 1-1).
 *
 * @param customNote 온보딩 '나만의 기준'. 앞뒤 공백을 자르고 남는 글이 없으면 null임. 저장만 하고 판정에는 쓰지 않음
 * @param dailyImpact 온보딩 '일상 영향'. 저장만 하고 판정에는 쓰지 않음
 */
public record ProfileDto(
        @NotNull List<@NotNull TriggerCode> triggers,
        @Size(max = 200) String customNote,
        @Min(1) @Max(5) @JsonDeserialize(using = StrictIntegerDeserializer.class) Integer dailyImpact) {

    public ProfileDto {
        // 길이 제한은 자른 뒤의 글에 적용됨
        customNote = customNote == null || customNote.isBlank() ? null : customNote.strip();
    }
}
