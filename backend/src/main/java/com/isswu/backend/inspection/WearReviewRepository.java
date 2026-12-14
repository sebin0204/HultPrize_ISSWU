package com.isswu.backend.inspection;

import com.isswu.backend.code.InspectionSource;
import com.isswu.backend.code.TriggerCode;
import com.isswu.backend.code.WearFeeling;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface WearReviewRepository extends JpaRepository<WearReview, Long> {

    boolean existsByInspectionId(Long inspectionId);

    @Query("""
            select r from WearReview r join fetch r.inspection i
            where i.user.id = :userId
            order by r.createdAt desc, r.id desc""")
    List<WearReview> findAllByUserId(Long userId);

    Optional<WearReview> findByInspectionId(Long inspectionId);

    /** 로그인 사용자가 공유 중인 후기. 최신순. */
    @Query("""
            select r from WearReview r join fetch r.inspection i join fetch i.user u
            where r.shared = true and i.source = :source and u.email is not null
            order by r.createdAt desc, r.id desc""")
    List<WearReview> findShared(InspectionSource source);

    @Query("select r.inspection.id from WearReview r where r.inspection.user.id = :userId")
    Set<Long> findReviewedInspectionIds(Long userId);

    /** 해당 느낌의 후기가 남은 검사 중 코드가 탐지된 검사 수. 한 검사에 근거가 여러 개여도 한 번만 셈. */
    @Query("""
            select d.code as code, count(distinct d.inspection.id) as inspectionCount
            from InspectionDetection d, WearReview r
            where r.inspection = d.inspection
              and d.inspection.user.id = :userId
              and r.feeling = :feeling
              and d.code in :codes
            group by d.code""")
    List<CodeCount> countDetectedInReviews(Long userId, WearFeeling feeling, Collection<TriggerCode> codes);

    interface CodeCount {

        TriggerCode getCode();

        long getInspectionCount();
    }
}
