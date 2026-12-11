package com.isswu.backend.inspection;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import org.hibernate.annotations.CreationTimestamp;

/** 착용 후기 (F-17). 검사 하나에 하나만 남김. */
@Entity
@Table(name = "wear_reviews")
public class WearReview {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "inspection_id", nullable = false, unique = true)
    private Inspection inspection;

    @Column(name = "feedbacks", nullable = false, columnDefinition = "text")
    private String feedbacksJson;

    @Column(name = "body_parts", nullable = false, columnDefinition = "text")
    private String bodyPartsJson;

    @Column(columnDefinition = "text")
    private String memo;

    private Integer rating;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    protected WearReview() {
    }

    WearReview(Inspection inspection, String feedbacksJson, String bodyPartsJson, String memo, Integer rating) {
        this.inspection = inspection;
        this.feedbacksJson = feedbacksJson;
        this.bodyPartsJson = bodyPartsJson;
        this.memo = memo;
        this.rating = rating;
    }

    Inspection getInspection() {
        return inspection;
    }

    String getFeedbacksJson() {
        return feedbacksJson;
    }

    String getBodyPartsJson() {
        return bodyPartsJson;
    }

    String getMemo() {
        return memo;
    }

    Integer getRating() {
        return rating;
    }

    LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
