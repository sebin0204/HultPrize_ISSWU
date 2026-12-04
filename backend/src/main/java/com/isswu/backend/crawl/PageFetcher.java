package com.isswu.backend.crawl;

import java.net.URI;

public interface PageFetcher {

    /** 응답 본문을 돌려줌. 차단을 포함해 받지 못하면 CRAWL_FAILED. */
    String fetch(URI uri);
}
