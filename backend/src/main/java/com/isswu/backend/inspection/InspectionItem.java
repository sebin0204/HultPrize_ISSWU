package com.isswu.backend.inspection;

import com.isswu.backend.code.AxisCode;
import com.isswu.backend.code.Verdict;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** 판정 결과 한 항목. */
@Entity
@Table(name = "inspection_items")
public class InspectionItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "inspection_id", nullable = false)
    private Inspection inspection;

    /** basis에 따라 TriggerCode 또는 AxisCode임. */
    @Column(nullable = false, length = 30)
    private String code;

    @Convert(converter = InspectionConverters.ItemVerdict.class)
    @Column(nullable = false, length = 20)
    private Verdict verdict;

    @Column(name = "evidences_json", nullable = false, columnDefinition = "mediumtext")
    private String evidencesJson;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    /** 내 기준 축 때문에 추가한 항목의 축. 프로필 항목과 일반 기준 항목은 null임. */
    @Convert(converter = InspectionConverters.RelatedAxis.class)
    @Column(name = "related_axis", length = 20)
    private AxisCode relatedAxis;

    protected InspectionItem() {
    }

    InspectionItem(
            Inspection inspection,
            String code,
            Verdict verdict,
            String evidencesJson,
            int sortOrder,
            AxisCode relatedAxis) {
        this.inspection = inspection;
        this.code = code;
        this.verdict = verdict;
        this.evidencesJson = evidencesJson;
        this.sortOrder = sortOrder;
        this.relatedAxis = relatedAxis;
    }

    String getCode() {
        return code;
    }

    Verdict getVerdict() {
        return verdict;
    }

    String getEvidencesJson() {
        return evidencesJson;
    }

    AxisCode getRelatedAxis() {
        return relatedAxis;
    }
}
