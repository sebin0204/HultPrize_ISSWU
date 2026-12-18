package com.isswu.backend.inspection;

import com.isswu.backend.code.TriggerCode;
import com.isswu.backend.code.TriggerCodeConverter;
import com.isswu.backend.code.WearFeeling;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import org.hibernate.annotations.ColumnDefault;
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

    @Convert(converter = InspectionConverters.Feeling.class)
    @Column(nullable = false, length = 20)
    private WearFeeling feeling;

    @Column(name = "discomforts", nullable = false, columnDefinition = "text")
    private String discomfortsJson;

    /** 직접 입력. 개인적인 내용일 수 있어 본인의 조회 말고는 내보내지 않음. */
    @Column(name = "other_text", columnDefinition = "text")
    private String otherText;

    /** 직접 입력을 AI가 분류한 항목. 못 맞췄거나 분류에 실패하면 null. */
    @Convert(converter = TriggerCodeConverter.class)
    @Column(name = "other_code", length = 40)
    private TriggerCode otherCode;

    @Column(name = "body_parts", nullable = false, columnDefinition = "text")
    private String bodyPartsJson;

    /** 공개 후기 글 (예전의 memo). 공유를 켜면 다른 사람에게 보임. */
    @Column(length = 500)
    private String content;

    private Integer rating;

    /** 다른 사용자에게 공유하는 중인지 (F-25). */
    @Column(nullable = false)
    @ColumnDefault("false")
    private boolean shared;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    protected WearReview() {
    }

    WearReview(
            Inspection inspection,
            WearFeeling feeling,
            String discomfortsJson,
            String otherText,
            TriggerCode otherCode,
            String bodyPartsJson,
            String content,
            Integer rating,
            boolean shared) {
        this.inspection = inspection;
        this.feeling = feeling;
        this.discomfortsJson = discomfortsJson;
        this.otherText = otherText;
        this.otherCode = otherCode;
        this.bodyPartsJson = bodyPartsJson;
        this.content = content;
        this.rating = rating;
        this.shared = shared;
    }

    void changeShared(boolean shared) {
        this.shared = shared;
    }

    Long getId() {
        return id;
    }

    boolean isShared() {
        return shared;
    }

    Inspection getInspection() {
        return inspection;
    }

    WearFeeling getFeeling() {
        return feeling;
    }

    String getDiscomfortsJson() {
        return discomfortsJson;
    }

    String getOtherText() {
        return otherText;
    }

    TriggerCode getOtherCode() {
        return otherCode;
    }

    String getBodyPartsJson() {
        return bodyPartsJson;
    }

    String getContent() {
        return content;
    }

    Integer getRating() {
        return rating;
    }

    LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
