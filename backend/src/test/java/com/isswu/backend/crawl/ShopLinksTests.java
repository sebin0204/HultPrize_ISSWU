package com.isswu.backend.crawl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.isswu.backend.common.error.ApiException;
import com.isswu.backend.common.error.ErrorCode;
import com.isswu.backend.config.CrawlProperties;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class ShopLinksTests {

    private static final String SHORT = "https://29cm.onelink.me/1080201211/3wcvlz1s";
    private static final CrawlProperties DOMAINS =
            new CrawlProperties(List.of("www.29cm.co.kr", "29cm.co.kr", "product.29cm.co.kr"), List.of());

    /** 네트워크 없이 정해 둔 응답을 돌려주고, 받은 요청을 기록함. */
    private static class FakeShortLinks implements ShortLinkFetcher {
        final List<URI> requests = new ArrayList<>();
        Response response = new Response(302, "https://www.29cm.co.kr/products/2852565?utm_source=share");

        @Override
        public Response fetch(URI shortLink) {
            requests.add(shortLink);
            return response;
        }
    }

    private final FakeShortLinks fake = new FakeShortLinks();
    private final ShopLinks links = new ShopLinks(DOMAINS, fake);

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

    @ParameterizedTest
    @CsvSource({
        "https://www.musinsa.com/products/3000000, 무신사",
        "https://m.musinsa.com/products/3000000, 무신사",
        "https://smartstore.naver.com/shop/products/1, 스마트스토어",
        "https://m.a-bly.com/goods/1, 에이블리"
    })
    void namesKnownUnsupportedShopWithoutAnyRequest(String url, String shopName) {
        assertThatThrownBy(() -> links.parse(url)).isInstanceOfSatisfying(ApiException.class, e -> {
            assertThat(e.code()).isEqualTo(ErrorCode.UNSUPPORTED_SHOP);
            assertThat(e.shopName()).isEqualTo(shopName);
        });
        assertThat(fake.requests).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "https://example.com/products/1",
        "https://blog.naver.com/abc/1",
        "https://www.musinsa.com.evil.com/products/1",
        "https://29cm.onelink.me.evil.com/a/b",
        "https://other.onelink.me/a/b",
        "http://29cm.onelink.me/1080201211/3wcvlz1s"
    })
    void leavesShopNameOutForUnknownHostsAndShortLinks(String url) {
        assertThatThrownBy(() -> links.parse(url)).isInstanceOfSatisfying(ApiException.class, e -> {
            assertThat(e.code()).isEqualTo(ErrorCode.UNSUPPORTED_SHOP);
            assertThat(e.shopName()).isNull();
        });
        assertThat(fake.requests).isEmpty();
    }

    @Test
    void supportsNothingWhenDomainListIsEmpty() {
        assertError(
                new ShopLinks(new CrawlProperties(null, null), fake),
                "https://www.29cm.co.kr/products/1",
                ErrorCode.UNSUPPORTED_SHOP);
    }

    @Test
    void readsProductNumberFromShortLinkLocationWithSingleRequest() {
        assertThat(links.parse("  " + SHORT + "?af_xp=social  "))
                .isEqualTo(new ProductLink(2852565, "https://www.29cm.co.kr/products/2852565"));
        assertThat(fake.requests).hasSize(1);
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "https://evil.example/products/2852565",
        "https://29cm.onelink.me/products/2852565",
        "https://www.29cm.co.kr/order/2852565",
        "https://www.29cm.co.kr/products/abc",
        "/products/2852565",
        "https://www.29cm.co.kr:99999/products/1 2",
        "https://29cm.onelink.me/1080201211/other",
        " "
    })
    void failsWhenShortLinkLocationIsNotAProduct(String location) {
        fake.response = new ShortLinkFetcher.Response(302, location);

        assertError(links, SHORT, ErrorCode.CRAWL_FAILED);
        assertThat(fake.requests).hasSize(1);
    }

    @Test
    void failsWhenShortLinkHasNoLocation() {
        fake.response = new ShortLinkFetcher.Response(302, null);

        assertError(links, SHORT, ErrorCode.CRAWL_FAILED);
    }

    @ParameterizedTest
    @ValueSource(ints = {200, 403, 404, 429, 500})
    void failsWhenShortLinkDoesNotRedirect(int status) {
        fake.response = new ShortLinkFetcher.Response(status, "https://www.29cm.co.kr/products/2852565");

        assertError(links, SHORT, ErrorCode.CRAWL_FAILED);
        assertThat(fake.requests).hasSize(1);
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "http://29cm.onelink.me/1080201211/3wcvlz1s",
        "https://other.onelink.me/1080201211/3wcvlz1s",
        "https://onelink.me/1080201211/3wcvlz1s",
        "https://29cm.onelink.me.evil.com/1080201211/3wcvlz1s",
        "https://29cm.onelink.me@evil.com/1080201211/3wcvlz1s",
        "https://user@29cm.onelink.me/1080201211/3wcvlz1s",
        "https://sub.29cm.onelink.me/1080201211/3wcvlz1s"
    })
    void doesNotTreatOtherOnelinkHostsAsShortLinks(String url) {
        assertError(links, url, ErrorCode.UNSUPPORTED_SHOP);
        assertThat(fake.requests).isEmpty();
    }

    @Test
    void doesNotRequestAnythingForRegularLinks() {
        links.parse("https://www.29cm.co.kr/products/2245061");

        assertThat(fake.requests).isEmpty();
    }

    private static void assertError(ShopLinks links, String url, ErrorCode expected) {
        assertThatThrownBy(() -> links.parse(url))
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.code()).isEqualTo(expected));
    }
}
