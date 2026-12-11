package com.isswu.backend.inspection;

import com.isswu.backend.code.EvidenceSource;
import com.isswu.backend.code.TriggerCode;
import com.isswu.backend.code.TriggerCodeConverter;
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

/** AI가 탐지한 근거 전체. 프로필 항목 여부와 관계없이 저장함 (F-19에서 횟수를 셈). */
@Entity
@Table(name = "inspection_detections")
public class InspectionDetection {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "inspection_id", nullable = false)
    private Inspection inspection;

    @Convert(converter = TriggerCodeConverter.class)
    @Column(nullable = false, length = 30)
    private TriggerCode code;

    @Convert(converter = InspectionConverters.DetectionSource.class)
    @Column(nullable = false, length = 20)
    private EvidenceSource source;

    @Column(nullable = false, columnDefinition = "text")
    private String evidence;

    protected InspectionDetection() {
    }

    InspectionDetection(Inspection inspection, TriggerCode code, EvidenceSource source, String evidence) {
        this.inspection = inspection;
        this.code = code;
        this.source = source;
        this.evidence = evidence;
    }

    TriggerCode getCode() {
        return code;
    }

    EvidenceSource getSource() {
        return source;
    }

    String getEvidence() {
        return evidence;
    }
}
