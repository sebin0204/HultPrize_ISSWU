package com.isswu.backend.crawl;

import java.net.URI;

/** 수집할 상품. {@code canonicalUrl}은 같은 상품이면 항상 같으며 캐시 키로 씀. */
public record ProductLink(long productId, String canonicalUrl) {

    static ProductLink of29cm(long productId) {
        return new ProductLink(productId, "https://www.29cm.co.kr/products/" + productId);
    }

    URI pageUri() {
        return URI.create(canonicalUrl);
    }
}
