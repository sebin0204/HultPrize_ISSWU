package com.isswu.backend.inspection;

import com.isswu.backend.code.GarmentType;
import com.isswu.backend.code.MaterialFilter;
import com.isswu.backend.common.error.ApiException;
import com.isswu.backend.common.error.ErrorCode;
import java.util.Arrays;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/** 후기 탭의 필터 (docs/api.md 1-10). 비어 있거나 false, null이면 거르지 않음. */
record SharedReviewFilter(
        boolean similar,
        boolean comfortable,
        Set<GarmentType> garmentTypes,
        Set<MaterialFilter> materials,
        boolean excludeMyMaterials,
        Integer minRating) {

    /** 쿼리 문자열을 읽음. 문서에 없는 값은 INVALID_INPUT. */
    static SharedReviewFilter parse(
            String similar,
            String comfortable,
            String garmentType,
            String material,
            String excludeMyMaterials,
            String minRating) {
        return new SharedReviewFilter(
                flag(similar),
                flag(comfortable),
                codes(garmentType, GarmentType::valueOf),
                codes(material, MaterialFilter::valueOf),
                flag(excludeMyMaterials),
                minRating(minRating));
    }

    /** 페이지 번호. 안 보내면 1. */
    static int page(String value) {
        if (value == null) {
            return 1;
        }
        if (!value.matches("[1-9][0-9]{0,8}")) {
            throw new ApiException(ErrorCode.INVALID_INPUT);
        }
        return Integer.parseInt(value);
    }

    private static boolean flag(String value) {
        if (value != null && !value.equals("true") && !value.equals("false")) {
            throw new ApiException(ErrorCode.INVALID_INPUT);
        }
        return "true".equals(value);
    }

    private static <T> Set<T> codes(String value, Function<String, T> parser) {
        if (value == null || value.isBlank()) {
            return Set.of();
        }
        try {
            return Arrays.stream(value.split(",", -1)).map(String::strip).map(parser).collect(Collectors.toSet());
        } catch (IllegalArgumentException e) {
            throw new ApiException(ErrorCode.INVALID_INPUT);
        }
    }

    private static Integer minRating(String value) {
        if (value == null) {
            return null;
        }
        if (!value.equals("3") && !value.equals("4")) {
            throw new ApiException(ErrorCode.INVALID_INPUT);
        }
        return Integer.valueOf(value);
    }
}
