package com.isswu.backend.inspection;

import com.isswu.backend.code.AxisCode;
import com.isswu.backend.code.EvidenceSource;
import com.isswu.backend.code.GarmentType;
import com.isswu.backend.code.InspectionSource;
import com.isswu.backend.code.JudgeBasis;
import com.isswu.backend.code.Verdict;
import com.isswu.backend.code.WearFeeling;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

/** 코드 값을 문자열 컬럼에 저장함. 변환기를 쓰는 이유는 TriggerCodeConverter와 같음. */
final class InspectionConverters {

    private InspectionConverters() {
    }

    abstract static class EnumName<E extends Enum<E>> implements AttributeConverter<E, String> {

        private final Class<E> type;

        EnumName(Class<E> type) {
            this.type = type;
        }

        @Override
        public String convertToDatabaseColumn(E value) {
            return value == null ? null : value.name();
        }

        @Override
        public E convertToEntityAttribute(String value) {
            return value == null ? null : Enum.valueOf(type, value);
        }
    }

    @Converter
    static class Source extends EnumName<InspectionSource> {
        Source() {
            super(InspectionSource.class);
        }
    }

    @Converter
    static class Feeling extends EnumName<WearFeeling> {
        Feeling() {
            super(WearFeeling.class);
        }
    }

    @Converter
    static class Garment extends EnumName<GarmentType> {
        Garment() {
            super(GarmentType.class);
        }
    }

    @Converter
    static class Basis extends EnumName<JudgeBasis> {
        Basis() {
            super(JudgeBasis.class);
        }
    }

    @Converter
    static class ItemVerdict extends EnumName<Verdict> {
        ItemVerdict() {
            super(Verdict.class);
        }
    }

    @Converter
    static class RelatedAxis extends EnumName<AxisCode> {
        RelatedAxis() {
            super(AxisCode.class);
        }
    }

    @Converter
    static class DetectionSource extends EnumName<EvidenceSource> {
        DetectionSource() {
            super(EvidenceSource.class);
        }
    }
}
