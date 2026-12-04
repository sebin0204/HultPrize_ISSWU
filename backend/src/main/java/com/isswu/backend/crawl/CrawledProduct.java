package com.isswu.backend.crawl;

import java.util.List;

/**
 * @param productText 상품명, 상세 설명, 상품정보 표를 합친 글. 소재 위치가 상품마다 달라 통째로 AI에 넘김
 * @param reviews 리뷰 본문만 담음. 작성자 정보는 읽지 않음
 */
public record CrawledProduct(String name, String imageUrl, String productText, List<String> reviews) {
}
