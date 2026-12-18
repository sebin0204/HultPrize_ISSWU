package com.isswu.backend.inspection;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.isswu.backend.ai.AiClient;
import com.isswu.backend.code.InspectionSource;
import com.isswu.backend.code.JudgeBasis;
import com.isswu.backend.code.TriggerCode;
import com.isswu.backend.code.TriggerType;
import com.isswu.backend.code.Verdict;
import com.isswu.backend.code.WearFeeling;
import com.isswu.backend.common.error.ApiException;
import com.isswu.backend.common.error.ErrorCode;
import com.isswu.backend.inspection.WearReviewResponse.ProfileSuggestion;
import com.isswu.backend.profile.ProfileService;
import com.isswu.backend.user.User;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/** 착용 후기 저장과 조회, weight 상향, 프로필 추가 제안 (F-17~F-19). */
@Service
public class WearReviewService {

    private static final String ALREADY_REVIEWED_MESSAGE = "이미 후기를 남긴 검사예요";
    private static final String NOT_SHAREABLE_MESSAGE = "캡처로 검사한 옷은 공유할 수 없어요";
    private static final double WEIGHT_STEP = 0.5;
    private static final int SUGGESTION_INTERVAL = 3;

    private final InspectionRepository inspectionRepository;
    private final WearReviewRepository wearReviewRepository;
    private final ProfileService profileService;
    private final ObjectMapper objectMapper;
    private final InspectionMapper mapper;
    private final AiClient aiClient;
    private final TransactionTemplate transaction;

    WearReviewService(
            InspectionRepository inspectionRepository,
            WearReviewRepository wearReviewRepository,
            ProfileService profileService,
            ObjectMapper objectMapper,
            InspectionMapper mapper,
            AiClient aiClient,
            PlatformTransactionManager transactionManager) {
        this.inspectionRepository = inspectionRepository;
        this.wearReviewRepository = wearReviewRepository;
        this.profileService = profileService;
        this.objectMapper = objectMapper;
        this.mapper = mapper;
        this.aiClient = aiClient;
        this.transaction = new TransactionTemplate(transactionManager);
    }

    /** 내 착용 후기 전체, 최신순 (api.md 1-9). */
    @Transactional(readOnly = true)
    public WearReviewListResponse list(User user) {
        return new WearReviewListResponse(wearReviewRepository.findAllByUserId(user.getId()).stream()
                .map(mapper::toReviewEntry)
                .toList());
    }

    /** 후기를 저장함. 직접 입력의 AI 분류는 오래 걸릴 수 있어 DB 잠금 밖에서 먼저 함. */
    public WearReviewResponse review(User user, long inspectionId, WearReviewRequest request) {
        validate(request);
        TriggerCode otherCode = null;
        if (request.otherText() != null || request.wantsShare()) {
            // 거절할 요청은 저장하기 전에 거르고, 그 직접 입력은 AI에 보내지 않음
            Inspection inspection = findReviewable(user, inspectionId);
            if (request.wantsShare()) {
                checkShareable(user, inspection);
            }
        }
        if (request.otherText() != null) {
            otherCode = aiClient.classifyDiscomfort(request.otherText()).orElse(null);
        }
        TriggerCode classified = otherCode;
        return transaction.execute(status -> save(user, inspectionId, request, classified));
    }

    /** 내 후기의 공유를 켜거나 끔. 끄는 것은 언제든 할 수 있음. */
    @Transactional
    public SharedRequest changeShared(User user, long inspectionId, boolean shared) {
        profileService.lock(user);
        Inspection inspection = inspectionRepository
                .findByIdAndUserId(inspectionId, user.getId())
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND));
        WearReview review = wearReviewRepository
                .findByInspectionId(inspectionId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND));
        if (shared) {
            checkShareable(user, inspection);
        }
        review.changeShared(shared);
        return new SharedRequest(shared);
    }

    /** 로그인 사용자의 링크 검사 후기만 공유할 수 있음. */
    private static void checkShareable(User user, Inspection inspection) {
        if (!user.isRegistered()) {
            throw new ApiException(ErrorCode.UNAUTHORIZED);
        }
        if (inspection.getSource() != InspectionSource.URL) {
            throw new ApiException(ErrorCode.INVALID_INPUT, NOT_SHAREABLE_MESSAGE);
        }
    }

    private static void validate(WearReviewRequest request) {
        boolean valid = switch (request.feeling()) {
            case COMFORTABLE -> request.discomforts().isEmpty()
                    && request.otherText() == null
                    && request.bodyParts().isEmpty();
            case UNCOMFORTABLE -> (!request.discomforts().isEmpty() || request.otherText() != null)
                    && request.discomforts().stream().noneMatch(code -> code.type() == TriggerType.MATERIAL);
        };
        if (!valid) {
            throw new ApiException(ErrorCode.INVALID_INPUT);
        }
    }

    private Inspection findReviewable(User user, long inspectionId) {
        Inspection inspection = inspectionRepository
                .findByIdAndUserId(inspectionId, user.getId())
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND));
        if (wearReviewRepository.existsByInspectionId(inspectionId)) {
            throw new ApiException(ErrorCode.INVALID_INPUT, ALREADY_REVIEWED_MESSAGE);
        }
        return inspection;
    }

    private WearReviewResponse save(User user, long inspectionId, WearReviewRequest request, TriggerCode otherCode) {
        // 같은 사용자의 후기를 차례로 처리해 중복 저장, weight 갱신 누락, 횟수 어긋남을 막음
        profileService.lock(user);
        Inspection inspection = findReviewable(user, inspectionId);
        // 후기를 남기면 자동으로 구매 완료 (api.md 1-6)
        inspection.markPurchased();
        wearReviewRepository.save(new WearReview(
                inspection,
                request.feeling(),
                write(request.discomforts()),
                request.otherText(),
                otherCode,
                write(request.bodyParts()),
                request.content(),
                request.rating(),
                request.wantsShare()));

        if (request.feeling() == WearFeeling.COMFORTABLE) {
            return new WearReviewResponse(List.of());
        }
        Set<TriggerCode> chosen = chosenCodes(request.discomforts(), otherCode);
        Set<TriggerCode> toRaise = materialCautionCodes(inspection);
        toRaise.addAll(chosen);
        profileService.increaseWeights(user, toRaise, WEIGHT_STEP);
        return new WearReviewResponse(suggestions(user, inspection, chosen));
    }

    /** 사용자가 고른 코드: 불편 항목과 직접 입력의 분류 결과. */
    private static Set<TriggerCode> chosenCodes(List<TriggerCode> discomforts, TriggerCode otherCode) {
        Set<TriggerCode> codes = EnumSet.noneOf(TriggerCode.class);
        codes.addAll(discomforts);
        if (otherCode != null) {
            codes.add(otherCode);
        }
        return codes;
    }

    /** 이 검사에서 주의였던 프로필의 소재 항목. DEFAULT 검사의 항목은 축 코드라서 올릴 항목이 없음. */
    private static Set<TriggerCode> materialCautionCodes(Inspection inspection) {
        Set<TriggerCode> codes = EnumSet.noneOf(TriggerCode.class);
        if (inspection.getBasis() == JudgeBasis.PROFILE) {
            inspection.getItems().stream()
                    .filter(item -> item.getVerdict() == Verdict.CAUTION && item.getRelatedAxis() == null)
                    .map(item -> TriggerCode.valueOf(item.getCode()))
                    .filter(code -> code.type() == TriggerType.MATERIAL)
                    .forEach(codes::add);
        }
        return codes;
    }

    /**
     * 프로필에 없는 코드 중 누적 횟수가 3의 배수가 된 것 (codes.md 순서). 구조·감각은 이번에 고른 코드를 고른 횟수로,
     * 소재는 이번 검사에서 탐지된 소재가 불편 기록에서 탐지된 횟수로 셈.
     */
    private List<ProfileSuggestion> suggestions(User user, Inspection inspection, Set<TriggerCode> chosen) {
        Set<TriggerCode> profile = profileService.getWeights(user).keySet();
        Map<TriggerCode, Long> counts = new EnumMap<>(TriggerCode.class);

        wearReviewRepository.findAllByUserId(user.getId()).stream()
                .filter(review -> review.getFeeling() == WearFeeling.UNCOMFORTABLE)
                .flatMap(review -> chosenCodes(readCodes(review.getDiscomfortsJson()), review.getOtherCode()).stream())
                .filter(code -> chosen.contains(code) && !profile.contains(code))
                .forEach(code -> counts.merge(code, 1L, Long::sum));

        Set<TriggerCode> materials = inspection.getDetections().stream()
                .map(InspectionDetection::getCode)
                .filter(code -> code.type() == TriggerType.MATERIAL && !profile.contains(code))
                .collect(Collectors.toCollection(() -> EnumSet.noneOf(TriggerCode.class)));
        if (!materials.isEmpty()) {
            wearReviewRepository
                    .countDetectedInReviews(user.getId(), WearFeeling.UNCOMFORTABLE, materials)
                    .forEach(count -> counts.put(count.getCode(), count.getInspectionCount()));
        }

        return counts.entrySet().stream()
                .filter(count -> count.getValue() % SUGGESTION_INTERVAL == 0)
                .map(count -> new ProfileSuggestion(
                        count.getKey(),
                        count.getKey().label(),
                        SuggestionReason.of(count.getKey(), count.getValue())))
                .toList();
    }

    private List<TriggerCode> readCodes(String json) {
        try {
            return objectMapper.readValue(json, new TypeReference<List<TriggerCode>>() {
            });
        } catch (JsonProcessingException e) {
            // 원본 메시지에는 저장된 값이 섞일 수 있어 원인을 붙이지 않음
            throw new IllegalStateException("저장된 불편 항목을 읽지 못함");
        }
    }

    private String write(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("착용 후기를 JSON으로 바꾸지 못함", e);
        }
    }
}
