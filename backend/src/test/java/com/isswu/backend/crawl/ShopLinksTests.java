package com.isswu.backend.crawl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.isswu.backend.common.error.ApiException;
import com.isswu.backend.common.error.ErrorCode;
import com.isswu.backend.config.CrawlProperties;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class ShopLinksTests {

    private final ShopLinks links = new ShopLinks(
            new CrawlProperties(List.of("www.29cm.co.kr", "29cm.co.kr", "product.29cm.co.kr"), List.of()));

    @ParameterizedTest
    @ValueSource(strings = {
        "https://www.29cm.co.kr/products/2245061",
        "  https://WWW.29CM.CO.KR/products/2245061/?utm_source=share#review ",
        "http://29cm.co.kr/products/2245061",
        "https://product.29cm.co.kr/catalog/2245061"
    })
    void turnsProductLinksIntoSameCanonicalUrl(String url) {
        assertThat(links.parse(url))
                .isEqualTo(new ProductLink(2245061, "https://www.29cm.co.kr/products/2245061"));
    }

    @ParameterizedTest
    @CsvSource({
        "https://example.com/products/1, UNSUPPORTED_SHOP",
        "https://www.29cm.co.kr.evil.com/products/1, UNSUPPORTED_SHOP",
        "https://www.29cm.co.kr@evil.com/products/1, UNSUPPORTED_SHOP",
        "https://www.29cm.co.kr/order/1, CRAWL_FAILED",
        "https://www.29cm.co.kr/products/abc, CRAWL_FAILED",
        "29cm.co.kr/products/1, INVALID_INPUT",
        "file:///etc/passwd, INVALID_INPUT",
        "니트 링크, INVALID_INPUT"
    })
    void rejectsOtherLinks(String url, ErrorCode expected) {
        assertError(links, url, expected);
    }

    @Test
    void supportsNothingWhenDomainListIsEmpty() {
        assertError(
                new ShopLinks(new CrawlProperties(null, null)),
                "https://www.29cm.co.kr/products/1",
                ErrorCode.UNSUPPORTED_SHOP);
    }

    private static void assertError(ShopLinks links, String url, ErrorCode expected) {
        assertThatThrownBy(() -> links.parse(url))
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.code()).isEqualTo(expected));
    }
}
