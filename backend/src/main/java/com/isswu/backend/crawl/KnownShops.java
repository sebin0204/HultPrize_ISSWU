package com.isswu.backend.crawl;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * 링크 검사를 지원하지 않는 알려진 쇼핑몰 (docs/codes.md 7-1). UNSUPPORTED_SHOP 응답의 shopName에만 씀.
 * 이 목록은 여기에서만 관리하고, 바꿀 때는 codes.md 7-1도 함께 고침. 호스트 문자열만 비교하며 어떤 요청도 보내지 않음.
 */
public final class KnownShops {

    private record Shop(String name, List<String> domains) {}

    private static final List<Shop> SHOPS = List.of(
            new Shop("무신사", List.of("musinsa.com")),
            new Shop("에이블리", List.of("a-bly.com")),
            new Shop("지그재그", List.of("zigzag.kr")),
            new Shop("쿠팡", List.of("coupang.com")),
            new Shop("W컨셉", List.of("wconcept.co.kr")),
            new Shop("SSF샵", List.of("ssfshop.com")),
            new Shop("LF몰", List.of("lfmall.co.kr")),
            new Shop("더한섬닷컴", List.of("thehandsome.com")),
            new Shop("S.I.VILLAGE", List.of("sivillage.com", "shinsegaev.com")),
            new Shop("코오롱몰", List.of("kolonmall.com")),
            // naver.com의 다른 하위 도메인(blog 등)은 포함하지 않음
            new Shop("스마트스토어", List.of("smartstore.naver.com")),
            new Shop("브랜디", List.of("brandi.co.kr")),
            new Shop("4910", List.of("4910.kr")),
            new Shop("퀸잇", List.of("queenit.kr")));

    private KnownShops() {}

    /** 호스트가 도메인과 정확히 같거나 그 하위 도메인이면 쇼핑몰 이름. 목록에 없으면 빈 값. */
    public static Optional<String> nameOf(String host) {
        if (host == null) {
            return Optional.empty();
        }
        String lower = host.toLowerCase(Locale.ROOT);
        return SHOPS.stream()
                .filter(shop -> shop.domains().stream()
                        .anyMatch(domain -> lower.equals(domain) || lower.endsWith("." + domain)))
                .map(Shop::name)
                .findFirst();
    }
}
