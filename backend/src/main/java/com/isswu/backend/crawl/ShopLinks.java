package com.isswu.backend.crawl;

import com.isswu.backend.common.error.ApiException;
import com.isswu.backend.common.error.ErrorCode;
import com.isswu.backend.config.CrawlProperties;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/**
 * 사용자가 넣은 링크에서 상품번호를 꺼냄. 입력한 주소로 직접 요청하지 않고
 * 상품번호로 만든 주소만 요청함.
 */
@Component
public class ShopLinks {

    private static final Pattern PRODUCT_PATH = Pattern.compile("/(?:products|catalog)/(\\d{1,12})/?");

    /** 지금 지원하는 쇼핑몰 코드 (docs/codes.md 7절). */
    public static final String SHOP_29CM = "29CM";

    private final CrawlProperties properties;

    public ShopLinks(CrawlProperties properties) {
        this.properties = properties;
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
        URI uri = toUri(url.strip());
        if (!properties.supportedDomains().contains(uri.getHost().toLowerCase(Locale.ROOT))) {
            throw new ApiException(ErrorCode.UNSUPPORTED_SHOP);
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
