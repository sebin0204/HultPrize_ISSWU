package com.isswu.backend.inspection;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.isswu.backend.ai.AiClient;
import com.isswu.backend.ai.AnalysisRequest;
import com.isswu.backend.ai.AnalysisResult;
import com.isswu.backend.crawl.Cm29Crawler;
import com.isswu.backend.crawl.CrawledProduct;
import com.isswu.backend.crawl.ProductLink;
import java.util.List;
import java.util.Optional;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;

/** 상품 링크의 수집과 분석. 결과를 analysis_cache에 저장해 재사용함. */
@Component
class ProductAnalyzer {

    /** analysis_json의 내용. {@code analysis}는 분석 전이면 null임. */
    record Entry(CrawledProduct product, String analyzer, AnalysisResult analysis) {
    }

    private final Cm29Crawler crawler;
    private final AiClient aiClient;
    private final AnalysisCacheRepository repository;
    private final ObjectMapper objectMapper;

    ProductAnalyzer(
            Cm29Crawler crawler, AiClient aiClient, AnalysisCacheRepository repository, ObjectMapper objectMapper) {
        this.crawler = crawler;
        this.aiClient = aiClient;
        this.repository = repository;
        this.objectMapper = objectMapper;
    }

    /**
     * 수집한 내용이 있으면 쇼핑몰에 다시 요청하지 않음. 분석기가 바뀌었으면 수집한 내용으로 다시 분석함.
     * 수집에 실패하면 아무것도 저장하지 않음.
     */
    Entry analyze(ProductLink link) {
        Optional<AnalysisCache> cached = repository.findByProductUrl(link.canonicalUrl());
        Entry entry = cached.map(cache -> read(cache.getAnalysisJson())).orElse(null);
        if (entry != null && aiClient.version().equals(entry.analyzer())) {
            return entry;
        }
        AnalysisCache cache = cached.orElse(null);
        CrawledProduct product;
        if (entry == null) {
            product = crawler.crawl(link);
            // AI 분석이 실패해도 다시 수집하지 않도록 먼저 저장함
            cache = store(link, null, new Entry(product, null, null));
        } else {
            product = entry.product();
        }
        AnalysisResult analysis =
                aiClient.analyze(new AnalysisRequest(product.productText(), List.of(), product.reviews()));
        Entry analyzed = new Entry(product, aiClient.version(), analysis);
        store(link, cache, analyzed);
        return analyzed;
    }

    private AnalysisCache store(ProductLink link, AnalysisCache cache, Entry entry) {
        String json = write(entry);
        try {
            if (cache == null) {
                return repository.saveAndFlush(new AnalysisCache(link.canonicalUrl(), json));
            }
            cache.update(json);
            return repository.saveAndFlush(cache);
        } catch (DataIntegrityViolationException e) {
            // 같은 상품의 요청이 동시에 들어와 다른 쪽이 먼저 저장한 경우
            return repository.findByProductUrl(link.canonicalUrl()).orElseThrow(() -> e);
        }
    }

    private String write(Entry entry) {
        try {
            return objectMapper.writeValueAsString(entry);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("분석 캐시를 JSON으로 바꾸지 못함", e);
        }
    }

    private Entry read(String json) {
        try {
            return objectMapper.readValue(json, Entry.class);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("분석 캐시를 읽지 못함", e);
        }
    }
}
