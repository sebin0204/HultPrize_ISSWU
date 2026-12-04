package com.isswu.backend.code;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

/**
 * TriggerCode를 문자열 컬럼에 저장함. {@code @Enumerated}를 쓰면 Hibernate가 값 목록을 DB 제약으로 만드는데,
 * ddl-auto는 코드가 늘어도 그 제약을 갱신하지 않으므로 변환기를 씀.
 */
@Converter
public class TriggerCodeConverter implements AttributeConverter<TriggerCode, String> {

    @Override
    public String convertToDatabaseColumn(TriggerCode code) {
        return code == null ? null : code.name();
    }

    @Override
    public TriggerCode convertToEntityAttribute(String value) {
        return value == null ? null : TriggerCode.valueOf(value);
    }
}
