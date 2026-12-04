package com.isswu.backend.profile;

import com.isswu.backend.code.TriggerCode;
import jakarta.validation.constraints.NotNull;
import java.util.List;

/** 프로필 요청·응답 본문 (docs/api.md 1-1). */
public record ProfileDto(@NotNull List<@NotNull TriggerCode> triggers) {
}
