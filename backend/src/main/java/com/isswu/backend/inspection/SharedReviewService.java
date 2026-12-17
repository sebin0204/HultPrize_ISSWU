package com.isswu.backend.inspection;

import com.fasterxml.jackson.core.type.TypeReference;
import com.isswu.backend.code.BodyPart;
import com.isswu.backend.code.EvidenceSource;
import com.isswu.backend.code.GarmentType;
import com.isswu.backend.code.InspectionSource;
import com.isswu.backend.code.MaterialFilter;
import com.isswu.backend.code.TriggerCode;
import com.isswu.backend.code.TriggerType;
import com.isswu.backend.code.WearFeeling;
import com.isswu.backend.common.error.ApiException;
import com.isswu.backend.crawl.ProductLink;
import com.isswu.backend.crawl.ShopLinks;
import com.isswu.backend.inspection.SharedReviewResponses.Card;
import com.isswu.backend.inspection.SharedReviewResponses.DiscomfortCount;
import com.isswu.backend.inspection.SharedReviewResponses.Product;
import com.isswu.backend.inspection.SharedReviewResponses.ProductReviews;
import com.isswu.backend.inspection.SharedReviewResponses.ResultSection;
import com.isswu.backend.inspection.SharedReviewResponses.ReviewPage;
import com.isswu.backend.inspection.SharedReviewResponses.Summary;
import com.isswu.backend.profile.ProfileService;
import com.isswu.backend.user.User;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 공유 후기 목록과 상품별 요약 (F-26, F-28, F-29). MVP 규모라 공유 후기를 모두 읽어 메모리에서 거르고 나눔.
 */
@Service
public class SharedReviewService {

    private static final int PAGE_SIZE = 20;
    private static final int TOP_DISCOMFORTS = 3;

    private final WearReviewRepository wearReviewRepository;
    private final ProductGarmentRepository garmentRepository;
    private final ProfileService profileService;
    private final ShopLinks shopLinks;
    private final InspectionMapper mapper;

    SharedReviewService(
            WearReviewRepository wearReviewRepository,
            ProductGarmentRepository garmentRepository,
            ProfileService profileService,
            ShopLinks shopLinks,
            InspectionMapper mapper) {
        this.wearReviewRepository = wearReviewRepository;
        this.garmentRepository = garmentRepository;
        this.profileService = profileService;
        this.shopLinks = shopLinks;
        this.mapper = mapper;
    }

    /** 공유 후기 한 건과 그 상품. */
    private record Shared(WearReview review, ProductLink link) {

        long authorId() {
            return review.getInspection().getUser().getId();
        }
    }

    /** 보는 사람. {@code similarAuthors}는 감각 프로필이 겹치는 다른 작성자임. */
    private record Viewer(long id, boolean similarAvailable, Set<TriggerCode> codes, Set<Long> similarAuthors) {

        boolean isSimilar(Shared shared) {
            return similarAuthors.contains(shared.authorId());
        }
    }

    @Transactional(readOnly = true)
    public ReviewPage list(User user, SharedReviewFilter filter, int page) {
        List<Shared> all = findShared(shared -> true);
        Viewer viewer = viewer(user, all);
        Map<Long, GarmentType> garments = garments(all);
        List<Shared> matched =
                all.stream().filter(shared -> matches(shared, filter, viewer, garments)).toList();
        return new ReviewPage(
                matched.size(),
                page,
                hasNext(matched, page),
                viewer.similarAvailable(),
                cards(pageOf(matched, page), viewer, garments));
    }

    @Transactional(readOnly = true)
    ProductReviews ofProduct(User user, long productId, int page) {
        List<Shared> all = findShared(shared -> shared.link().productId() == productId);
        Viewer viewer = viewer(user, all);
        return new ProductReviews(
                summarize(all, viewer),
                page,
                hasNext(all, page),
                viewer.similarAvailable(),
                cards(pageOf(all, page), viewer, garments(all)));
    }

    /** 결과지의 후기 칸. 캡처 검사거나 상품을 알 수 없는 링크면 null. */
    ResultSection resultSection(User user, Inspection inspection) {
        Optional<ProductLink> link = inspection.getSource() == InspectionSource.URL
                ? parse(inspection.getProductUrl())
                : Optional.empty();
        if (link.isEmpty()) {
            return null;
        }
        List<Shared> all = findShared(shared -> shared.link().equals(link.get()));
        Viewer viewer = viewer(user, all);
        Summary summary = summarize(all, viewer);
        return new ResultSection(
                ShopLinks.SHOP_29CM,
                link.get().productId(),
                summary.totalCount(),
                summary.comfortableCount(),
                summary.uncomfortableCount(),
                summary.topDiscomforts(),
                summary.similarCount());
    }

    /** 최신순. 링크에서 상품을 알 수 없는 예전 기록은 뺌. */
    private List<Shared> findShared(Predicate<Shared> condition) {
        return wearReviewRepository.findShared(InspectionSource.URL).stream()
                .flatMap(review -> parse(review.getInspection().getProductUrl())
                        .map(link -> new Shared(review, link))
                        .stream())
                .filter(condition)
                .toList();
    }

    private Optional<ProductLink> parse(String url) {
        try {
            return Optional.of(shopLinks.parse(url));
        } catch (ApiException e) {
            return Optional.empty();
        }
    }

    /** 비슷한 감각은 둘 다 지금 프로필로 비교함. 게스트이거나 프로필이 비어 있으면 쓰지 않음. */
    private Viewer viewer(User user, List<Shared> reviews) {
        Set<TriggerCode> codes = profileService.getWeights(user).keySet();
        boolean available = user.isRegistered() && !codes.isEmpty();
        if (!available) {
            return new Viewer(user.getId(), false, codes, Set.of());
        }
        Set<Long> authors = reviews.stream()
                .map(Shared::authorId)
                .filter(id -> id != user.getId().longValue())
                .collect(Collectors.toSet());
        Set<Long> similar = profileService.getCodesByUserIds(authors).entrySet().stream()
                .filter(entry -> !Collections.disjoint(entry.getValue(), codes))
                .map(Map.Entry::getKey)
                .collect(Collectors.toSet());
        return new Viewer(user.getId(), true, codes, similar);
    }

    private Map<Long, GarmentType> garments(List<Shared> reviews) {
        if (reviews.isEmpty()) {
            return Map.of();
        }
        Set<Long> products = reviews.stream().map(shared -> shared.link().productId()).collect(Collectors.toSet());
        return garmentRepository.findByShopAndProductNoIn(ShopLinks.SHOP_29CM, products).stream()
                .collect(Collectors.toMap(ProductGarment::getProductNo, ProductGarment::getGarmentType));
    }

    private boolean matches(
            Shared shared, SharedReviewFilter filter, Viewer viewer, Map<Long, GarmentType> garments) {
        WearReview review = shared.review();
        if (filter.similar() && viewer.similarAvailable() && !viewer.isSimilar(shared)) {
            return false;
        }
        if (filter.comfortable() && review.getFeeling() != WearFeeling.COMFORTABLE) {
            return false;
        }
        GarmentType garment = garments.getOrDefault(shared.link().productId(), GarmentType.OTHER);
        if (!filter.garmentTypes().isEmpty() && !filter.garmentTypes().contains(garment)) {
            return false;
        }
        if (!filter.words().isEmpty() && !nameHasAll(shared.review().getInspection().getProductName(), filter.words())) {
            return false;
        }
        if (filter.minRating() != null
                && (review.getRating() == null || review.getRating() < filter.minRating())) {
            return false;
        }
        if (!filter.materials().isEmpty()
                && Collections.disjoint(materialsOf(review.getInspection()), filter.materials())) {
            return false;
        }
        return !filter.excludeMyMaterials() || !hasDislikedMaterial(review.getInspection(), viewer);
    }

    /** 상품 이름에 모든 단어가 들어 있는지. 대소문자는 구분하지 않고, 이름이 없으면 맞지 않음. */
    private static boolean nameHasAll(String name, List<String> words) {
        if (name == null) {
            return false;
        }
        String lower = name.toLowerCase(Locale.ROOT);
        return words.stream().allMatch(lower::contains);
    }

    /** 내 프로필의 소재가 들어갔거나, 소재를 읽지 못한 옷. 싫은 소재가 없으면 아무것도 해당하지 않음. */
    private boolean hasDislikedMaterial(Inspection inspection, Viewer viewer) {
        Set<MaterialFilter> disliked = MaterialFilter.of(List.copyOf(viewer.codes()));
        if (disliked.isEmpty()) {
            return false;
        }
        return mapper.toMaterials(inspection).isEmpty()
                || !Collections.disjoint(materialsOf(inspection), disliked);
    }

    /** 혼용률의 소재와 상품 정보에서 탐지한 소재 (codes.md 8절). 리뷰에서만 탐지한 소재는 넣지 않음. */
    private Set<MaterialFilter> materialsOf(Inspection inspection) {
        Set<MaterialFilter> filters = EnumSet.noneOf(MaterialFilter.class);
        mapper.toMaterials(inspection).forEach(material -> filters.addAll(material.code() != null
                ? MaterialFilter.of(List.of(material.code()))
                : MaterialFilter.ofName(material.label())));
        filters.addAll(MaterialFilter.of(inspection.getDetections().stream()
                .filter(detection -> detection.getSource() == EvidenceSource.PRODUCT)
                .map(InspectionDetection::getCode)
                .filter(code -> code.type() == TriggerType.MATERIAL)
                .toList()));
        return filters;
    }

    private static <T> List<T> pageOf(List<T> items, int page) {
        return items.stream().skip((page - 1L) * PAGE_SIZE).limit(PAGE_SIZE).toList();
    }

    private static boolean hasNext(List<?> items, int page) {
        return items.size() > (long) page * PAGE_SIZE;
    }

    private List<Card> cards(List<Shared> reviews, Viewer viewer, Map<Long, GarmentType> garments) {
        return reviews.stream().map(shared -> card(shared, viewer, garments)).toList();
    }

    private Card card(Shared shared, Viewer viewer, Map<Long, GarmentType> garments) {
        WearReview review = shared.review();
        Inspection inspection = review.getInspection();
        return new Card(
                review.getId(),
                inspection.getUser().getNickname(),
                shared.authorId() == viewer.id(),
                viewer.isSimilar(shared),
                review.getRating(),
                review.getFeeling(),
                mapper.read(review.getDiscomfortsJson(), new TypeReference<List<TriggerCode>>() {
                }),
                review.getOtherCode(),
                mapper.read(review.getBodyPartsJson(), new TypeReference<List<BodyPart>>() {
                }),
                review.getContent(),
                review.getCreatedAt(),
                new Product(
                        ShopLinks.SHOP_29CM,
                        shared.link().productId(),
                        inspection.getProductName(),
                        shared.link().canonicalUrl(),
                        inspection.getImageUrl(),
                        garments.get(shared.link().productId()),
                        mapper.toMaterials(inspection)));
    }

    /** 불편 항목은 고른 것과 직접 입력의 분류를 후기당 한 번씩 셈. */
    private Summary summarize(List<Shared> reviews, Viewer viewer) {
        int comfortable = 0;
        Map<TriggerCode, Integer> counts = new EnumMap<>(TriggerCode.class);
        for (Shared shared : reviews) {
            WearReview review = shared.review();
            if (review.getFeeling() == WearFeeling.COMFORTABLE) {
                comfortable++;
                continue;
            }
            Set<TriggerCode> chosen = EnumSet.noneOf(TriggerCode.class);
            chosen.addAll(mapper.read(review.getDiscomfortsJson(), new TypeReference<List<TriggerCode>>() {
            }));
            if (review.getOtherCode() != null) {
                chosen.add(review.getOtherCode());
            }
            chosen.forEach(code -> counts.merge(code, 1, Integer::sum));
        }
        // EnumMap은 codes.md 순서라서 개수가 같으면 그 순서가 유지됨
        List<DiscomfortCount> top = counts.entrySet().stream()
                .map(entry -> new DiscomfortCount(entry.getKey(), entry.getValue()))
                .sorted(Comparator.comparingInt(DiscomfortCount::count).reversed())
                .limit(TOP_DISCOMFORTS)
                .toList();
        Integer similarCount = viewer.similarAvailable()
                ? (int) reviews.stream().filter(viewer::isSimilar).map(Shared::authorId).distinct().count()
                : null;
        return new Summary(reviews.size(), comfortable, reviews.size() - comfortable, top, similarCount);
    }
}
