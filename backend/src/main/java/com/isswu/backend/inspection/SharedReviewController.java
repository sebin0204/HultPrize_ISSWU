package com.isswu.backend.inspection;

import com.isswu.backend.common.error.ApiException;
import com.isswu.backend.common.error.ErrorCode;
import com.isswu.backend.crawl.ShopLinks;
import com.isswu.backend.user.CurrentUser;
import com.isswu.backend.user.User;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 공유 후기 API (F-28, F-29). 게스트도 볼 수 있음. */
@RestController
@RequestMapping("/api")
public class SharedReviewController {

    private final SharedReviewService sharedReviewService;

    public SharedReviewController(SharedReviewService sharedReviewService) {
        this.sharedReviewService = sharedReviewService;
    }

    @Operation(summary = "후기 탭 목록, 최신순 20개씩 (F-28)",
            description = "garmentType, material은 쉼표로 여러 개. minRating은 3 또는 4. q는 상품 이름 검색(단어가 모두 들어 있는 것)")
    @GetMapping("/shared-reviews")
    public SharedReviewResponses.ReviewPage list(
            @CurrentUser User user,
            @RequestParam(name = "page", required = false) String page,
            @RequestParam(name = "similar", required = false) String similar,
            @RequestParam(name = "comfortable", required = false) String comfortable,
            @RequestParam(name = "garmentType", required = false) String garmentType,
            @RequestParam(name = "material", required = false) String material,
            @RequestParam(name = "excludeMyMaterials", required = false) String excludeMyMaterials,
            @RequestParam(name = "minRating", required = false) String minRating,
            @RequestParam(name = "q", required = false) String q) {
        SharedReviewFilter filter = SharedReviewFilter.parse(
                similar, comfortable, garmentType, material, excludeMyMaterials, minRating, q);
        return sharedReviewService.list(user, filter, SharedReviewFilter.page(page));
    }

    @Operation(summary = "상품 하나의 공유 후기 요약과 목록 (F-29)")
    @GetMapping("/products/{shop}/{productId}/shared-reviews")
    public SharedReviewResponses.ProductReviews ofProduct(
            @CurrentUser User user,
            @PathVariable("shop") String shop,
            @PathVariable("productId") String productId,
            @RequestParam(name = "page", required = false) String page) {
        if (!ShopLinks.SHOP_29CM.equals(shop) || !productId.matches("[0-9]{1,12}")) {
            throw new ApiException(ErrorCode.INVALID_INPUT);
        }
        return sharedReviewService.ofProduct(user, Long.parseLong(productId), SharedReviewFilter.page(page));
    }
}
