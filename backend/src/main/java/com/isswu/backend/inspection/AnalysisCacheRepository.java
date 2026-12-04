package com.isswu.backend.inspection;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AnalysisCacheRepository extends JpaRepository<AnalysisCache, Long> {

    Optional<AnalysisCache> findByProductUrl(String productUrl);
}
