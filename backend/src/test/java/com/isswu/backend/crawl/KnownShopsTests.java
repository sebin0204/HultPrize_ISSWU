package com.isswu.backend.crawl;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class KnownShopsTests {

    @ParameterizedTest
    @CsvSource({
        "www.musinsa.com, 무신사",
        "musinsa.com, 무신사",
        "WWW.MUSINSA.COM, 무신사",
        "m.musinsa.com, 무신사",
        "store.musinsa.com, 무신사",
        "m.a-bly.com, 에이블리",
        "zigzag.kr, 지그재그",
        "www.coupang.com, 쿠팡",
        "www.sivillage.com, S.I.VILLAGE",
        "www.shinsegaev.com, S.I.VILLAGE",
        "smartstore.naver.com, 스마트스토어",
        "www.kolonmall.com, 코오롱몰",
        "web.queenit.kr, 퀸잇"
    })
    void findsKnownShopByExactOrSubdomain(String host, String name) {
        assertThat(KnownShops.nameOf(host)).contains(name);
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "example.com",
        "www.29cm.co.kr",
        "musinsa.com.evil.com",
        "notmusinsa.com",
        "evilmusinsa.com",
        "musinsa.co.kr",
        "naver.com",
        "blog.naver.com",
        "shopping.naver.com",
        "m.smartstore.naver.com.evil.com",
        "29cm.onelink.me",
        "other.onelink.me"
    })
    void ignoresHostsNotInList(String host) {
        assertThat(KnownShops.nameOf(host)).isEmpty();
    }

    @Test
    void ignoresMissingHost() {
        assertThat(KnownShops.nameOf(null)).isEmpty();
    }
}
