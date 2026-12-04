package com.isswu.backend.crawl;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.isswu.backend.common.error.ApiException;
import com.isswu.backend.common.error.ErrorCode;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.StringJoiner;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.nodes.Node;
import org.jsoup.nodes.TextNode;
import org.jsoup.select.NodeTraversor;
import org.jsoup.select.NodeVisitor;
import org.springframework.stereotype.Component;

/** 29CM 상품 페이지와 리뷰 API에서 상품 하나를 수집함 (F-06). 요청은 상품당 2번임. */
@Component
public class Cm29Crawler {

    static final int MAX_REVIEWS = 100;
    private static final String REVIEW_API = "https://review-api.29cm.co.kr/api/v4/reviews";

    private final PageFetcher fetcher;
    private final ObjectMapper objectMapper;

    public Cm29Crawler(PageFetcher fetcher, ObjectMapper objectMapper) {
        this.fetcher = fetcher;
        this.objectMapper = objectMapper;
    }

    public CrawledProduct crawl(ProductLink link) {
        Document page = Jsoup.parse(fetcher.fetch(link.pageUri()));
        // 상품 정보가 없으면 차단 안내 화면이나 다른 페이지로 봄
        JsonNode product = findProductData(page);
        String name = product.path("name").asText("").strip();
        if (name.isEmpty()) {
            throw new ApiException(ErrorCode.CRAWL_FAILED);
        }
        return new CrawledProduct(name, imageUrl(page), productText(page, name, product), reviews(link));
    }

    private JsonNode findProductData(Document page) {
        for (Element script : page.select("script[type=application/ld+json]")) {
            JsonNode data = readJson(script.data());
            if ("Product".equals(data.path("@type").asText())) {
                return data;
            }
        }
        throw new ApiException(ErrorCode.CRAWL_FAILED);
    }

    private static String imageUrl(Document page) {
        Element image = page.selectFirst("meta[property=og:image]");
        return image == null || image.attr("content").isBlank() ? null : image.attr("content");
    }

    /** AI 분석 서비스가 상품명을 읽을 수 있도록 첫 줄을 "상품명: "으로 시작함. */
    private static String productText(Document page, String name, JsonNode product) {
        StringJoiner text = new StringJoiner("\n");
        text.add("상품명: " + name);
        addIfPresent(text, "브랜드: ", product.path("brand").path("name").asText(""));
        addIfPresent(text, "분류: ", product.path("category").asText(""));
        addIfPresent(text, "", section(page, "상품설명"));
        addIfPresent(text, "", section(page, "상품정보"));
        return text.toString();
    }

    private static void addIfPresent(StringJoiner text, String prefix, String value) {
        if (!value.isBlank()) {
            text.add(prefix + value);
        }
    }

    /** 제목이 {@code title}인 영역의 글. 없으면 빈 문자열. */
    private static String section(Document page, String title) {
        return page.select("h2").stream()
                .filter(heading -> heading.text().strip().equals(title))
                .findFirst()
                .map(heading -> lines(heading.parent()))
                .orElse("");
    }

    /** 원문 표기를 유지하면서 줄 단위로 읽음. 표는 "항목: 값" 한 줄로 만듦. */
    private static String lines(Element element) {
        StringBuilder raw = new StringBuilder();
        NodeTraversor.traverse(
                new NodeVisitor() {
                    @Override
                    public void head(Node node, int depth) {
                        if (node instanceof TextNode text) {
                            raw.append(text.getWholeText());
                        } else if (node instanceof Element child) {
                            if (child.normalName().equals("br") || isLineBreaking(child)) {
                                raw.append('\n');
                            } else if (child.normalName().equals("td")) {
                                raw.append(": ");
                            }
                        }
                    }

                    @Override
                    public void tail(Node node, int depth) {
                        if (node instanceof Element child && isLineBreaking(child)) {
                            raw.append('\n');
                        }
                    }
                },
                element);
        return String.join(
                "\n",
                raw.toString().replace("﻿", "").lines()
                        .map(String::strip)
                        .filter(line -> !line.isEmpty())
                        .toList());
    }

    private static boolean isLineBreaking(Element element) {
        return element.isBlock() && !element.normalName().equals("th") && !element.normalName().equals("td");
    }

    private List<String> reviews(ProductLink link) {
        URI uri = URI.create(REVIEW_API + "?itemId=" + link.productId() + "&page=0&size=" + MAX_REVIEWS);
        JsonNode response = readJson(fetcher.fetch(uri));
        if (!"SUCCESS".equals(response.path("result").asText())) {
            throw new ApiException(ErrorCode.CRAWL_FAILED);
        }
        List<String> contents = new ArrayList<>();
        for (JsonNode review : response.path("data").path("results")) {
            String content = review.path("contents").asText("").strip();
            if (!content.isEmpty() && contents.size() < MAX_REVIEWS) {
                contents.add(content);
            }
        }
        return contents;
    }

    private JsonNode readJson(String json) {
        try {
            return objectMapper.readTree(json);
        } catch (JsonProcessingException e) {
            throw new ApiException(ErrorCode.CRAWL_FAILED);
        }
    }
}
