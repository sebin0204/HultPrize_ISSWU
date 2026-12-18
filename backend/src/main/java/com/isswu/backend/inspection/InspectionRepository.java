package com.isswu.backend.inspection;

import com.isswu.backend.code.InspectionSource;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface InspectionRepository extends JpaRepository<Inspection, Long> {

    Optional<Inspection> findByIdAndUserId(Long id, Long userId);

    /** 최신순. 판정 개수를 세려고 items를 함께 읽음. */
    @Query("""
            select i from Inspection i left join fetch i.items
            where i.user.id = :userId
            order by i.createdAt desc, i.id desc""")
    List<Inspection> findHistory(Long userId);

    /** 다시 검사하면 덮어쓸 후보. 구매 표시나 후기와 상관없이 해당 검사 방식의 기록 전부, 최신순. */
    @Query("""
            select i from Inspection i
            where i.user.id = :userId and i.source = :source
            order by i.createdAt desc, i.id desc""")
    List<Inspection> findBySource(Long userId, InspectionSource source);
}
