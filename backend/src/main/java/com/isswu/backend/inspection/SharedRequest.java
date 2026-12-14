package com.isswu.backend.inspection;

import jakarta.validation.constraints.NotNull;

/** 후기 공유를 켜고 끄는 요청과 응답 (docs/api.md 1-7). */
public record SharedRequest(@NotNull Boolean shared) {
}
