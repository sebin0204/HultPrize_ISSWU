package com.isswu.backend.profile;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProfileTriggerRepository extends JpaRepository<ProfileTrigger, Long> {

    List<ProfileTrigger> findByUserId(Long userId);

    List<ProfileTrigger> findByUserIdIn(Collection<Long> userIds);
}
