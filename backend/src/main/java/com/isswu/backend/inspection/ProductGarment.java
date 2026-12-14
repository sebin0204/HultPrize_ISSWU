package com.isswu.backend.inspection;

import com.isswu.backend.code.GarmentType;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/** 상품의 옷 종류 (F-27). 분류에 성공한 상품만 저장함. */
@Entity
@Table(name = "product_garments", uniqueConstraints = @UniqueConstraint(columnNames = {"shop", "product_no"}))
public class ProductGarment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 10)
    private String shop;

    @Column(name = "product_no", nullable = false)
    private long productNo;

    @Convert(converter = InspectionConverters.Garment.class)
    @Column(name = "garment_type", nullable = false, length = 30)
    private GarmentType garmentType;

    protected ProductGarment() {
    }

    ProductGarment(String shop, long productNo, GarmentType garmentType) {
        this.shop = shop;
        this.productNo = productNo;
        this.garmentType = garmentType;
    }

    long getProductNo() {
        return productNo;
    }

    GarmentType getGarmentType() {
        return garmentType;
    }
}
