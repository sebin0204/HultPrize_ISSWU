package com.isswu.backend.inspection;

import com.isswu.backend.common.error.ApiException;
import com.isswu.backend.common.error.ErrorCode;
import com.isswu.backend.user.CurrentUser;
import com.isswu.backend.user.User;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** 검사 API. AI 분석은 아직 mock임. */
@RestController
@RequestMapping("/api/inspections")
public class InspectionController {

    private final InspectionService inspectionService;

    public InspectionController(InspectionService inspectionService) {
        this.inspectionService = inspectionService;
    }

    @Operation(summary = "링크로 검사 (F-06, F-08), AI 분석은 mock")
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public InspectionResponse createFromUrl(
            @CurrentUser User user, @Valid @RequestBody UrlInspectionRequest request) {
        return inspectionService.inspectUrl(user, request.url());
    }

    @Operation(summary = "캡처로 검사 (F-05, F-08), AI 분석은 mock")
    @PostMapping(path = "/capture", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public InspectionResponse createFromCapture(
            @CurrentUser User user,
            @RequestPart("images") List<MultipartFile> images,
            @RequestParam(name = "productName", required = false) String productName) {
        if (images.stream().anyMatch(MultipartFile::isEmpty)) {
            throw new ApiException(ErrorCode.INVALID_INPUT);
        }
        return inspectionService.inspectCapture(user, productName);
    }

    @Operation(summary = "검사 결과 조회")
    @GetMapping("/{id}")
    public InspectionResponse get(@CurrentUser User user, @PathVariable("id") long id) {
        return inspectionService.get(user, id);
    }
}
