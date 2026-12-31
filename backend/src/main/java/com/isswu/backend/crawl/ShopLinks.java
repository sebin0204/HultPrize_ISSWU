package com.isswu.backend.crawl;

import com.isswu.backend.common.error.ApiException;
import com.isswu.backend.common.error.ErrorCode;
import com.isswu.backend.config.CrawlProperties;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * 사용자가 넣은 링크에서 상품번호를 꺼냄. 입력한 주소로 직접 요청하지 않고
 * 상품번호로 만든 주소만 요청함. 단 하나, 29CM 앱의 공유 단축 링크(https://29cm.onelink.me/...)는
 * 상품번호를 알 수 없어 GET 한 번(리다이렉트 미추적)으로 Location만 읽음.
 */
@Component
public class ShopLinks {

    private static final Logger log = LoggerFactory.getLogger(ShopLinks.class);
    /** 29CM 앱 공유 링크의 호스트. 다른 onelink 호스트는 지원하지 않음. */
    private static final String SHORT_LINK_HOST = "29cm.onelink.me";

    private static final Pattern PRODUCT_PATH = Pattern.compile("/(?:products|catalog)/(\\d{1,12})/?");

    /** 지금 지원하는 쇼핑몰 코드 (docs/codes.md 7절). */
    public static final String SHOP_29CM = "29CM";

    private final CrawlProperties properties;
    private final ShortLinkFetcher shortLinkFetcher;

    public ShopLinks(CrawlProperties properties, ShortLinkFetcher shortLinkFetcher) {
        this.properties = properties;
        this.shortLinkFetcher = shortLinkFetcher;
    }

    /** 29CM 앱 공유 단축 링크인지. https이고 호스트가 정확히 29cm.onelink.me일 때만 참. */
    public static boolean isShortLink(String url) {
        try {
            URI uri = new URI(url.strip());
            return "https".equalsIgnoreCase(uri.getScheme())
                    && uri.getUserInfo() == null
                    && (uri.getPort() == -1 || uri.getPort() == 443)
                    && uri.getHost() != null
                    && uri.getHost().equalsIgnoreCase(SHORT_LINK_HOST);
        } catch (URISyntaxException e) {
            return false;
        }
    }

    /** 검사 결과에 보여 줄 쇼핑몰 이름. 29CM 링크가 아니거나 링크가 없으면 null. */
    public static String shopName(String url) {
        if (url == null) {
            return null;
        }
        try {
            String host = new URI(url.strip()).getHost();
            if (host == null) {
                return null;
            }
            String lower = host.toLowerCase(Locale.ROOT);
            return lower.equals("29cm.co.kr") || lower.endsWith(".29cm.co.kr") ? SHOP_29CM : null;
        } catch (URISyntaxException e) {
            return null;
        }
    }

    public ProductLink parse(String url) {
        String stripped = url.strip();
        if (isShortLink(stripped)) {
            return resolveShortLink(URI.create(stripped));
        }
        return parseDirect(stripped);
    }

    /** 단축 링크에 GET을 한 번 보내 Location의 상품번호를 꺼냄. Location으로는 더 요청하지 않음. */
    private ProductLink resolveShortLink(URI shortLink) {
        ShortLinkFetcher.Response response = shortLinkFetcher.fetch(shortLink);
        boolean redirect = response.status() / 100 == 3;
        if (!redirect || response.location() == null || response.location().isBlank()) {
            log.warn("단축 링크 확인 실패: HTTP {}", response.status());
            throw new ApiException(ErrorCode.CRAWL_FAILED);
        }
        try {
            // Location이 상대 경로여도 단축 링크 호스트로 풀려 지원 도메인 검사에서 걸러짐
            ProductLink link = parseDirect(shortLink.resolve(response.location().strip()).toString());
            log.info("단축 링크 확인: HTTP {} 상품 {}", response.status(), link.productId());
            return link;
        } catch (ApiException | IllegalArgumentException e) {
            log.warn("단축 링크 확인 실패: HTTP {} 상품 링크가 아님", response.status());
            throw new ApiException(ErrorCode.CRAWL_FAILED);
        }
    }

    private ProductLink parseDirect(String url) {
        URI uri = toUri(url);
        if (!properties.supportedDomains().contains(uri.getHost().toLowerCase(Locale.ROOT))) {
            // 호스트 문자열만 보고 이름을 붙임. 입력한 주소로는 요청하지 않음
            throw new ApiException(
                    ErrorCode.UNSUPPORTED_SHOP,
                    ErrorCode.UNSUPPORTED_SHOP.message(),
                    KnownShops.nameOf(uri.getHost()).orElse(null));
        }
        Matcher path = PRODUCT_PATH.matcher(uri.getPath());
        if (!path.matches()) {
            throw new ApiException(ErrorCode.CRAWL_FAILED);
        }
        return ProductLink.of29cm(Long.parseLong(path.group(1)));
    }

    private static URI toUri(String url) {
        try {
            URI uri = new URI(url);
            boolean web = "http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme());
            if (web && uri.getHost() != null) {
                return uri;
            }
        } catch (URISyntaxException e) {
            // 아래에서 같은 에러로 처리함
        }
        throw new ApiException(ErrorCode.INVALID_INPUT);
    }
}
