package com.isswu.backend.inspection;

import com.isswu.backend.user.CurrentUser;
import com.isswu.backend.user.User;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 내 착용 기록 API. 후기를 남기는 요청은 {@link InspectionController}에 있음. */
@RestController
@RequestMapping("/api/wear-reviews")
public class WearReviewController {

    private final WearReviewService wearReviewService;

    public WearReviewController(WearReviewService wearReviewService) {
        this.wearReviewService = wearReviewService;
    }

    @Operation(summary = "내 착용 기록, 최신순 (F-17)")
    @GetMapping
    public WearReviewListResponse list(@CurrentUser User user) {
        return wearReviewService.list(user);
    }
}
