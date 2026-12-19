package com.isswu.backend.crawl;

import com.isswu.backend.common.error.ApiException;
import com.isswu.backend.common.error.ErrorCode;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * JDK HttpClient의 기본 요청으로 GET을 한 번만 보냄. 리다이렉트를 따라가지 않고 재시도도 하지 않으며,
 * 막히면 우회하지 않고 실패로 처리함. 단축 링크 전체와 Location은 추적 파라미터가 있을 수 있어 로그에 남기지 않음.
 */
@Component
public class HttpShortLinkFetcher implements ShortLinkFetcher {

    private static final Logger log = LoggerFactory.getLogger(HttpShortLinkFetcher.class);
    private static final Duration TIMEOUT = Duration.ofSeconds(5);

    private final HttpClient client = HttpClient.newBuilder()
            .connectTimeout(TIMEOUT)
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();

    @Override
    public Response fetch(URI shortLink) {
        HttpRequest request = HttpRequest.newBuilder(shortLink).timeout(TIMEOUT).build();
        try {
            HttpResponse<Void> response = client.send(request, HttpResponse.BodyHandlers.discarding());
            return new Response(
                    response.statusCode(), response.headers().firstValue("Location").orElse(null));
        } catch (IOException e) {
            log.warn("단축 링크 확인 실패: {}", e.getClass().getSimpleName());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        throw new ApiException(ErrorCode.CRAWL_FAILED);
    }
}
