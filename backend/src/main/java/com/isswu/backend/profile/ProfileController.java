package com.isswu.backend.profile;

import com.isswu.backend.user.CurrentUser;
import com.isswu.backend.user.User;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/profile")
public class ProfileController {

    private final ProfileService profileService;

    public ProfileController(ProfileService profileService) {
        this.profileService = profileService;
    }

    @Operation(summary = "감각 프로필 조회 (F-04)")
    @GetMapping
    public ProfileDto get(@CurrentUser User user) {
        return new ProfileDto(profileService.getTriggers(user));
    }

    @Operation(summary = "감각 프로필 저장, 전체 교체 (F-03, F-04)", description = "건너뛰기는 빈 배열로 저장함")
    @PutMapping
    public ProfileDto put(@CurrentUser User user, @Valid @RequestBody ProfileDto request) {
        return new ProfileDto(profileService.replaceTriggers(user, request.triggers()));
    }
}
