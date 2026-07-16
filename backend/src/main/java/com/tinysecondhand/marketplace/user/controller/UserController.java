package com.tinysecondhand.marketplace.user.controller;

import com.tinysecondhand.marketplace.common.security.CurrentUser;
import com.tinysecondhand.marketplace.user.dto.UserDtos;
import com.tinysecondhand.marketplace.user.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/users")
public class UserController {
    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/{userId}")
    public UserDtos.ProfileResponse publicProfile(@PathVariable Long userId) {
        return userService.profile(userId);
    }

    @GetMapping("/me/profile")
    public UserDtos.ProfileResponse myProfile() {
        return userService.profile(CurrentUser.require().id());
    }

    @PatchMapping("/me/profile")
    public UserDtos.ProfileResponse updateProfile(
            @Valid @RequestBody UserDtos.ProfileUpdateRequest request) {
        return userService.update(CurrentUser.require().id(), request);
    }

    @PostMapping("/me/profile/image")
    public UserDtos.ProfileResponse updateProfileImage(@RequestParam MultipartFile file) {
        return userService.updateProfileImage(CurrentUser.require().id(), file);
    }

    @GetMapping("/me/blocks")
    public List<UserDtos.BlockedUserResponse> blocks() {
        return userService.blockedUsers(CurrentUser.require().id());
    }

    @PostMapping("/me/blocks/{blockedId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void block(@PathVariable Long blockedId) {
        userService.block(CurrentUser.require().id(), blockedId);
    }

    @DeleteMapping("/me/blocks/{blockedId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void unblock(@PathVariable Long blockedId) {
        userService.unblock(CurrentUser.require().id(), blockedId);
    }

    @DeleteMapping("/me")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void withdraw(HttpServletRequest request) {
        userService.withdraw(CurrentUser.require().id());
        request.getSession().invalidate();
    }
}
