package com.isswu.backend.crawl;

import java.net.URI;

/** 단축 링크에 GET을 한 번 보내 응답의 상태 코드와 Location만 읽음. 리다이렉트는 따라가지 않음. */
public interface ShortLinkFetcher {

    /** 요청을 보내지 못하면(시간 초과 등) CRAWL_FAILED. */
    Response fetch(URI shortLink);

    /** {@code location}은 응답에 Location 헤더가 없으면 null. */
    record Response(int status, String location) {}
}
