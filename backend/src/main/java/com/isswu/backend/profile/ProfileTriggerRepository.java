package com.isswu.backend.profile;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProfileTriggerRepository extends JpaRepository<ProfileTrigger, Long> {

    List<ProfileTrigger> findByUserId(Long userId);
}
