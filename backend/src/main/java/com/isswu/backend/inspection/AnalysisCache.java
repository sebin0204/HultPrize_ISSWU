package com.isswu.backend.inspection;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import org.hibernate.annotations.CreationTimestamp;

/** 상품별 수집·분석 결과. 같은 상품을 다시 요청하지 않으려고 저장함. */
@Entity
@Table(name = "analysis_cache")
public class AnalysisCache {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "product_url", nullable = false, unique = true)
    private String productUrl;

    @Column(name = "analysis_json", nullable = false, columnDefinition = "mediumtext")
    private String analysisJson;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    protected AnalysisCache() {
    }

    AnalysisCache(String productUrl, String analysisJson) {
        this.productUrl = productUrl;
        this.analysisJson = analysisJson;
    }

    String getAnalysisJson() {
        return analysisJson;
    }

    void update(String analysisJson) {
        this.analysisJson = analysisJson;
    }
}
