package com.isswu.backend.profile;

import com.isswu.backend.code.TriggerCode;
import com.isswu.backend.user.User;
import com.isswu.backend.user.UserRepository;
import java.util.Collection;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProfileService {

    private final ProfileTriggerRepository profileTriggerRepository;
    private final UserRepository userRepository;

    public ProfileService(ProfileTriggerRepository profileTriggerRepository, UserRepository userRepository) {
        this.profileTriggerRepository = profileTriggerRepository;
        this.userRepository = userRepository;
    }

    /** 저장된 항목을 codes.md 순서로 돌려줌. */
    @Transactional(readOnly = true)
    public List<TriggerCode> getTriggers(User user) {
        return profileTriggerRepository.findByUserId(user.getId()).stream()
                .map(ProfileTrigger::getTriggerCode)
                .sorted()
                .toList();
    }

    /** 전체 교체. 계속 남는 항목은 weight를 유지하고, 빠진 항목은 삭제함. */
    @Transactional
    public List<TriggerCode> replaceTriggers(User user, Collection<TriggerCode> requested) {
        User locked = userRepository.findForUpdate(user.getId()).orElseThrow();
        Set<TriggerCode> toAdd = EnumSet.noneOf(TriggerCode.class);
        toAdd.addAll(requested);
        List<TriggerCode> result = List.copyOf(toAdd);

        for (ProfileTrigger existing : profileTriggerRepository.findByUserId(locked.getId())) {
            if (!toAdd.remove(existing.getTriggerCode())) {
                profileTriggerRepository.delete(existing);
            }
        }
        profileTriggerRepository.saveAll(
                toAdd.stream().map(code -> new ProfileTrigger(locked, code)).toList());
        return result;
    }
}
