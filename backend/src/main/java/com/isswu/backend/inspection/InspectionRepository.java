package com.isswu.backend.inspection;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InspectionRepository extends JpaRepository<Inspection, Long> {

    Optional<Inspection> findByIdAndUserId(Long id, Long userId);
}
