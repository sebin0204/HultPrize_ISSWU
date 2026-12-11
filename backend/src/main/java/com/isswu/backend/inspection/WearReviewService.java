package com.isswu.backend.inspection;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.isswu.backend.code.JudgeBasis;
import com.isswu.backend.code.TriggerCode;
import com.isswu.backend.code.Verdict;
import com.isswu.backend.code.WearFeedback;
import com.isswu.backend.common.error.ApiException;
import com.isswu.backend.common.error.ErrorCode;
import com.isswu.backend.inspection.WearReviewRepository.CodeCount;
import com.isswu.backend.inspection.WearReviewResponse.ProfileSuggestion;
import com.isswu.backend.profile.ProfileService;
import com.isswu.backend.user.User;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 착용 후기 저장과 조회, weight 상향, 프로필 추가 제안 (F-17~F-19). */
@Service
public class WearReviewService {

    private static final String ALREADY_REVIEWED_MESSAGE = "이미 후기를 남긴 검사예요";
    private static final double WEIGHT_STEP = 0.5;
    private static final int SUGGESTION_INTERVAL = 3;

    private final InspectionRepository inspectionRepository;
    private final WearReviewRepository wearReviewRepository;
    private final ProfileService profileService;
    private final ObjectMapper objectMapper;
    private final InspectionMapper mapper;

    WearReviewService(
            InspectionRepository inspectionRepository,
            WearReviewRepository wearReviewRepository,
            ProfileService profileService,
            ObjectMapper objectMapper,
            InspectionMapper mapper) {
        this.inspectionRepository = inspectionRepository;
        this.wearReviewRepository = wearReviewRepository;
        this.profileService = profileService;
        this.objectMapper = objectMapper;
        this.mapper = mapper;
    }

    /** 내 착용 후기 전체, 최신순 (api.md 1-9). */
    @Transactional(readOnly = true)
    public WearReviewListResponse list(User user) {
        return new WearReviewListResponse(wearReviewRepository.findAllByUserId(user.getId()).stream()
                .map(mapper::toReviewEntry)
                .toList());
    }

    @Transactional
    public WearReviewResponse review(User user, long inspectionId, WearReviewRequest request) {
        boolean comfortable = request.feedbacks().contains(WearFeedback.COMFORTABLE);
        if (comfortable && request.feedbacks().size() > 1) {
            throw new ApiException(ErrorCode.INVALID_INPUT);
        }
        // 같은 사용자의 후기를 차례로 처리해 중복 저장, weight 갱신 누락, 횟수 어긋남을 막음
        profileService.lock(user);

        Inspection inspection = inspectionRepository
                .findByIdAndUserId(inspectionId, user.getId())
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND));
        if (wearReviewRepository.existsByInspectionId(inspectionId)) {
            throw new ApiException(ErrorCode.INVALID_INPUT, ALREADY_REVIEWED_MESSAGE);
        }
        wearReviewRepository.save(new WearReview(
                inspection,
                write(request.feedbacks()),
                write(request.bodyParts()),
                request.memo(),
                request.rating()));

        if (comfortable) {
            return new WearReviewResponse(List.of());
        }
        profileService.increaseWeights(user, cautionCodes(inspection), WEIGHT_STEP);
        return new WearReviewResponse(suggestions(user, inspection));
    }

    /** 프로필 항목만 올림(관련 주의 제외). DEFAULT 검사의 항목은 축 코드라서 올릴 항목이 없음. */
    private static Set<TriggerCode> cautionCodes(Inspection inspection) {
        Set<TriggerCode> codes = EnumSet.noneOf(TriggerCode.class);
        if (inspection.getBasis() == JudgeBasis.PROFILE) {
            inspection.getItems().stream()
                    .filter(item -> item.getVerdict() == Verdict.CAUTION && item.getRelatedAxis() == null)
                    .forEach(item -> codes.add(TriggerCode.valueOf(item.getCode())));
        }
        return codes;
    }

    /** 이번 검사에서 탐지됐고 프로필에 없는 코드 중, 누적 횟수가 3의 배수가 된 것. codes.md 순서임. */
    private List<ProfileSuggestion> suggestions(User user, Inspection inspection) {
        Set<TriggerCode> candidates = inspection.getDetections().stream()
                .map(InspectionDetection::getCode)
                .collect(Collectors.toCollection(() -> EnumSet.noneOf(TriggerCode.class)));
        candidates.removeAll(profileService.getWeights(user).keySet());
        if (candidates.isEmpty()) {
            return List.of();
        }
        return wearReviewRepository.countUncomfortableDetections(user.getId(), candidates).stream()
                .filter(count -> count.getInspectionCount() % SUGGESTION_INTERVAL == 0)
                .sorted(Comparator.comparing(CodeCount::getCode))
                .map(count -> new ProfileSuggestion(
                        count.getCode(),
                        count.getCode().label(),
                        SuggestionReason.of(count.getCode(), count.getInspectionCount())))
                .toList();
    }

    private String write(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("착용 후기를 JSON으로 바꾸지 못함", e);
        }
    }
}
