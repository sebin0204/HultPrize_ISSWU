package com.isswu.backend.inspection;

import com.isswu.backend.code.AxisCode;
import com.isswu.backend.code.EvidenceSource;
import com.isswu.backend.code.InspectionSource;
import com.isswu.backend.code.JudgeBasis;
import com.isswu.backend.code.TriggerCode;
import com.isswu.backend.code.Verdict;
import com.isswu.backend.user.User;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "inspections")
public class Inspection {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Convert(converter = InspectionConverters.Source.class)
    @Column(nullable = false, length = 20)
    private InspectionSource source;

    @Column(name = "product_name", columnDefinition = "text")
    private String productName;

    @Column(name = "product_url", columnDefinition = "text")
    private String productUrl;

    @Column(name = "image_url", columnDefinition = "text")
    private String imageUrl;

    @Column(name = "materials_json", nullable = false, columnDefinition = "text")
    private String materialsJson;

    @Column(name = "axis_scores_json", nullable = false, columnDefinition = "text")
    private String axisScoresJson;

    @Convert(converter = InspectionConverters.Basis.class)
    @Column(nullable = false, length = 20)
    private JudgeBasis basis;

    @Column(nullable = false)
    private boolean purchased;

    /** 수집한 리뷰 수. 캡처 검사와 이 컬럼이 생기기 전의 검사는 null임. */
    @Column(name = "review_count")
    private Integer reviewCount;

    /** 검사한 시각. 같은 상품을 다시 검사해 덮어쓰면 바뀜. */
    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @OneToMany(mappedBy = "inspection", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("sortOrder")
    private List<InspectionItem> items = new ArrayList<>();

    @OneToMany(mappedBy = "inspection", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<InspectionDetection> detections = new ArrayList<>();

    protected Inspection() {
    }

    Inspection(
            User user,
            InspectionSource source,
            String productName,
            String productUrl,
            String imageUrl,
            Integer reviewCount,
            String materialsJson,
            String axisScoresJson,
            JudgeBasis basis) {
        this.user = user;
        this.source = source;
        this.productName = productName;
        this.productUrl = productUrl;
        this.imageUrl = imageUrl;
        this.reviewCount = reviewCount;
        this.materialsJson = materialsJson;
        this.axisScoresJson = axisScoresJson;
        this.basis = basis;
        // 저장 직후의 응답과 이후 조회 결과가 같도록 초 단위로 맞춤
        this.createdAt = LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS);
    }

    void addItem(String code, Verdict verdict, String evidencesJson, AxisCode relatedAxis) {
        items.add(new InspectionItem(this, code, verdict, evidencesJson, items.size(), relatedAxis));
    }

    /** id와 소유자는 두고 검사 결과와 검사 시각을 새 것으로 바꿈 (api.md 1-2). */
    void overwriteWith(Inspection fresh) {
        source = fresh.source;
        productName = fresh.productName;
        productUrl = fresh.productUrl;
        imageUrl = fresh.imageUrl;
        reviewCount = fresh.reviewCount;
        materialsJson = fresh.materialsJson;
        axisScoresJson = fresh.axisScoresJson;
        basis = fresh.basis;
        createdAt = fresh.createdAt;
        items.clear();
        fresh.items.forEach(item ->
                addItem(item.getCode(), item.getVerdict(), item.getEvidencesJson(), item.getRelatedAxis()));
        detections.clear();
        fresh.detections.forEach(detection ->
                addDetection(detection.getCode(), detection.getSource(), detection.getEvidence()));
    }

    void markPurchased() {
        purchased = true;
    }

    void addDetection(TriggerCode code, EvidenceSource source, String evidence) {
        detections.add(new InspectionDetection(this, code, source, evidence));
    }

    Long getId() {
        return id;
    }

    User getUser() {
        return user;
    }

    InspectionSource getSource() {
        return source;
    }

    String getProductName() {
        return productName;
    }

    String getProductUrl() {
        return productUrl;
    }

    String getImageUrl() {
        return imageUrl;
    }

    Integer getReviewCount() {
        return reviewCount;
    }

    String getMaterialsJson() {
        return materialsJson;
    }

    String getAxisScoresJson() {
        return axisScoresJson;
    }

    JudgeBasis getBasis() {
        return basis;
    }

    boolean isPurchased() {
        return purchased;
    }

    LocalDateTime getCreatedAt() {
        return createdAt;
    }

    List<InspectionItem> getItems() {
        return items;
    }

    List<InspectionDetection> getDetections() {
        return detections;
    }
}
