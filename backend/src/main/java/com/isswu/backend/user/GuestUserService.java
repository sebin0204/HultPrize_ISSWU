package com.isswu.backend.user;

import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

@Service
public class GuestUserService {

    private final UserRepository userRepository;

    public GuestUserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    /** 처음 보는 게스트 ID면 사용자를 만듦. 조회와 저장은 각각 별도 트랜잭션임. */
    public User findOrCreate(UUID guestId) {
        return userRepository.findByGuestIdAndEmailIsNull(guestId).orElseGet(() -> create(guestId));
    }

    private User create(UUID guestId) {
        try {
            return userRepository.saveAndFlush(new User(guestId));
        } catch (DataIntegrityViolationException e) {
            // 같은 ID의 첫 요청이 동시에 들어와 다른 쪽이 먼저 저장한 경우
            return userRepository.findByGuestIdAndEmailIsNull(guestId).orElseThrow(() -> e);
        }
    }
}
