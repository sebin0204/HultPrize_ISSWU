package com.isswu.backend.inspection;

import com.isswu.backend.user.CurrentUser;
import com.isswu.backend.user.User;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** 검사 API. */
@RestController
@RequestMapping("/api/inspections")
public class InspectionController {

    private final InspectionService inspectionService;
    private final WearReviewService wearReviewService;

    public InspectionController(InspectionService inspectionService, WearReviewService wearReviewService) {
        this.inspectionService = inspectionService;
        this.wearReviewService = wearReviewService;
    }

    @Operation(summary = "링크로 검사 (F-06, F-08)")
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public InspectionResponse createFromUrl(
            @CurrentUser User user, @Valid @RequestBody UrlInspectionRequest request) {
        return inspectionService.inspectUrl(user, request.url());
    }

    @Operation(summary = "캡처로 검사 (F-05, F-08)",
            description = "PNG/JPEG/WEBP 최대 5장, 장당 8MB. 이미지는 저장하지 않음. 최악의 경우 약 2분 걸림")
    @PostMapping(path = "/capture", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public InspectionResponse createFromCapture(
            @CurrentUser User user,
            @RequestPart("images") List<MultipartFile> images,
            @RequestParam(name = "productName", required = false) String productName) {
        return inspectionService.inspectCapture(user, CaptureImages.toBase64(images), productName);
    }

    @Operation(summary = "검사 기록 목록, 최신순 (F-15)")
    @GetMapping
    public InspectionListResponse list(@CurrentUser User user) {
        return inspectionService.list(user);
    }

    @Operation(summary = "검사 기록 삭제 (F-15)", description = "구매 표시와 착용 후기도 함께 지움")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@CurrentUser User user, @PathVariable("id") long id) {
        inspectionService.delete(user, id);
    }

    @Operation(summary = "구매 표시 (F-16)")
    @PostMapping("/{id}/purchase")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void purchase(@CurrentUser User user, @PathVariable("id") long id) {
        inspectionService.markPurchased(user, id);
    }

    @Operation(summary = "착용 후기 (F-17~F-19)",
            description = "검사당 한 번만 남길 수 있음. COMFORTABLE은 단독으로 보냄. 제안이 없으면 빈 배열")
    @PostMapping("/{id}/wear-review")
    @ResponseStatus(HttpStatus.CREATED)
    public WearReviewResponse review(
            @CurrentUser User user, @PathVariable("id") long id, @Valid @RequestBody WearReviewRequest request) {
        return wearReviewService.review(user, id, request);
    }

    @Operation(summary = "후기 공유 켜기·끄기 (F-25)")
    @PutMapping("/{id}/wear-review/shared")
    public SharedRequest changeShared(
            @CurrentUser User user, @PathVariable("id") long id, @Valid @RequestBody SharedRequest request) {
        return wearReviewService.changeShared(user, id, request.shared());
    }

    @Operation(summary = "검사 결과 조회")
    @GetMapping("/{id}")
    public InspectionResponse get(@CurrentUser User user, @PathVariable("id") long id) {
        return inspectionService.get(user, id);
    }
}
