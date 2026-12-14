package com.isswu.backend.inspection;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProductGarmentRepository extends JpaRepository<ProductGarment, Long> {

    boolean existsByShopAndProductNo(String shop, long productNo);

    List<ProductGarment> findByShopAndProductNoIn(String shop, Collection<Long> productNos);
}
