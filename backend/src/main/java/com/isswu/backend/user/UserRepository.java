package com.isswu.backend.user;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByGuestId(UUID guestId);

    /** 게스트만 찾음. 계정은 X-Guest-Id로 접근할 수 없음. */
    Optional<User> findByGuestIdAndEmailIsNull(UUID guestId);

    Optional<User> findByEmail(String email);

    /** 가입이 겹쳐도 한 게스트가 한 계정에만 이어지도록 행을 잠금. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from User u where u.guestId = :guestId and u.email is null")
    Optional<User> findGuestForUpdate(UUID guestId);

    /** 같은 사용자의 변경 요청이 겹치지 않도록 행을 잠금. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from User u where u.id = :id")
    Optional<User> findForUpdate(Long id);
}
