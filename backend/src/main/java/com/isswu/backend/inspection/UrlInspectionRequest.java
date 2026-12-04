package com.isswu.backend.inspection;

import jakarta.validation.constraints.NotBlank;

/** 링크 검사 요청 본문 (docs/api.md 1-2). */
public record UrlInspectionRequest(@NotBlank String url) {
}
