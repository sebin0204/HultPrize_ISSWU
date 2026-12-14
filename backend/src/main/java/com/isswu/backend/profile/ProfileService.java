package com.isswu.backend.profile;

import com.isswu.backend.code.TriggerCode;
import com.isswu.backend.user.User;
import com.isswu.backend.user.UserRepository;
import java.util.EnumSet;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProfileService {

    private final ProfileTriggerRepository profileTriggerRepository;
    private final UserRepository userRepository;

    public ProfileService(ProfileTriggerRepository profileTriggerRepository, UserRepository userRepository) {
        this.profileTriggerRepository = profileTriggerRepository;
        this.userRepository = userRepository;
    }

    /** 저장된 프로필을 돌려줌. 항목은 codes.md 순서임. */
    @Transactional(readOnly = true)
    public ProfileDto get(User user) {
        List<TriggerCode> triggers = profileTriggerRepository.findByUserId(user.getId()).stream()
                .map(ProfileTrigger::getTriggerCode)
                .sorted()
                .toList();
        return new ProfileDto(triggers, user.getCustomNote(), user.getDailyImpact());
    }

    /** 프로필 항목별 내부 weight. 판정(F-08)과 정렬(F-11)에 씀. */
    @Transactional(readOnly = true)
    public Map<TriggerCode, Double> getWeights(User user) {
        return profileTriggerRepository.findByUserId(user.getId()).stream()
                .collect(Collectors.toMap(ProfileTrigger::getTriggerCode, ProfileTrigger::getWeight));
    }

    /** 같은 사용자의 프로필을 바꾸는 작업이 차례로 실행되게 트랜잭션이 끝날 때까지 잠금. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void lock(User user) {
        userRepository.findForUpdate(user.getId()).orElseThrow();
    }

    /** 사용자별 프로필 항목. 항목이 없는 사용자는 담지 않음. */
    @Transactional(readOnly = true)
    public Map<Long, Set<TriggerCode>> getCodesByUserIds(Collection<Long> userIds) {
        if (userIds.isEmpty()) {
            return Map.of();
        }
        return profileTriggerRepository.findByUserIdIn(userIds).stream()
                .collect(Collectors.groupingBy(
                        ProfileTrigger::getUserId,
                        Collectors.mapping(ProfileTrigger::getTriggerCode, Collectors.toSet())));
    }

    /** 프로필에 있는 항목만 weight를 올림. */
    @Transactional
    public void increaseWeights(User user, Set<TriggerCode> codes, double amount) {
        profileTriggerRepository.findByUserId(user.getId()).stream()
                .filter(trigger -> codes.contains(trigger.getTriggerCode()))
                .forEach(trigger -> trigger.increaseWeight(amount));
    }

    /** 전체 교체. 계속 남는 항목은 weight를 유지하고, 빠진 항목은 삭제함. */
    @Transactional
    public ProfileDto replace(User user, ProfileDto requested) {
        User locked = userRepository.findForUpdate(user.getId()).orElseThrow();
        locked.updateOnboardingAnswers(requested.customNote(), requested.dailyImpact());
        Set<TriggerCode> toAdd = EnumSet.noneOf(TriggerCode.class);
        toAdd.addAll(requested.triggers());
        List<TriggerCode> result = List.copyOf(toAdd);

        for (ProfileTrigger existing : profileTriggerRepository.findByUserId(locked.getId())) {
            if (!toAdd.remove(existing.getTriggerCode())) {
                profileTriggerRepository.delete(existing);
            }
        }
        profileTriggerRepository.saveAll(
                toAdd.stream().map(code -> new ProfileTrigger(locked, code)).toList());
        return new ProfileDto(result, requested.customNote(), requested.dailyImpact());
    }
}
