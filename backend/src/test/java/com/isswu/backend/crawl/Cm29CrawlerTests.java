package com.isswu.backend.crawl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.isswu.backend.common.error.ApiException;
import com.isswu.backend.common.error.ErrorCode;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class Cm29CrawlerTests {

    private static final ProductLink LINK = ProductLink.of29cm(123);

    private final List<URI> requests = new ArrayList<>();

    @Test
    void collectsWholeDescriptionAndInfoTableAsText() {
        CrawledProduct product = crawl(responses(Cm29Fixtures.page("울 니트"), Cm29Fixtures.reviews()));

        assertThat(product.name()).isEqualTo("울 니트");
        assertThat(product.imageUrl()).isEqualTo("https://example.com/img.jpg");
        assertThat(product.productText().lines()).containsExactly(
                "상품명: 울 니트",
                "브랜드: 브랜드",
                "분류: 니트",
                "상품설명",
                "DETAIL",
                "Wool 30%",
                "Acrylic 70%",
                "- 허리 전체를 밴딩 처리해",
                "편안함",
                "상품정보",
                "제품 소재: 상세 페이지 참고",
                "색상: Grey");
    }

    @Test
    void keepsOnlyReviewContents() throws Exception {
        CrawledProduct product =
                crawl(responses(Cm29Fixtures.page("니트"), Cm29Fixtures.reviews("까슬해요", " ", "편해요")));

        assertThat(product.reviews()).containsExactly("까슬해요", "편해요");
        assertThat(new ObjectMapper().writeValueAsString(product))
                .doesNotContain("abc*****", "1234567", "165cm", "46kg");
    }

    @Test
    void requestsPageAndAtMostHundredReviewsOnce() {
        crawl(responses(Cm29Fixtures.page("니트"), Cm29Fixtures.reviews()));

        assertThat(requests).containsExactly(
                URI.create("https://www.29cm.co.kr/products/123"),
                URI.create("https://review-api.29cm.co.kr/api/v4/reviews?itemId=123&page=0&size=100"));
    }

    @Test
    void continuesWithoutDescriptionAndReviews() {
        String page = "<html><head><script type=\"application/ld+json\">"
                + "{\"@type\":\"Product\",\"name\":\"이미지 상품\"}</script></head><body></body></html>";

        CrawledProduct product = crawl(responses(page, "{\"result\":\"SUCCESS\",\"data\":{\"results\":null}}"));

        assertThat(product.productText()).isEqualTo("상품명: 이미지 상품");
        assertThat(product.imageUrl()).isNull();
        assertThat(product.reviews()).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "<html><title>Attention Required! | Cloudflare</title></html>",
        "<script type=\"application/ld+json\">not json</script>",
        "<script type=\"application/ld+json\">{\"@type\":\"Product\"}</script>"
    })
    void failsWhenPageHasNoProduct(String page) {
        assertCrawlFailed(responses(page, Cm29Fixtures.reviews()));
        assertThat(requests).hasSize(1);
    }

    @ParameterizedTest
    @ValueSource(strings = {"<html>blocked</html>", "{\"result\":\"FAIL\"}"})
    void failsWhenReviewResponseIsNotSuccess(String reviews) {
        assertCrawlFailed(responses(Cm29Fixtures.page("니트"), reviews));
    }

    private static Function<URI, String> responses(String page, String reviews) {
        return uri -> uri.getHost().startsWith("review-api") ? reviews : page;
    }

    private CrawledProduct crawl(Function<URI, String> responses) {
        PageFetcher fetcher = uri -> {
            requests.add(uri);
            return responses.apply(uri);
        };
        return new Cm29Crawler(fetcher, new ObjectMapper()).crawl(LINK);
    }

    private void assertCrawlFailed(Function<URI, String> responses) {
        assertThatThrownBy(() -> crawl(responses))
                .isInstanceOfSatisfying(
                        ApiException.class, e -> assertThat(e.code()).isEqualTo(ErrorCode.CRAWL_FAILED));
    }
}
