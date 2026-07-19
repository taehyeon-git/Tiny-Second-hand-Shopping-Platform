package com.tinysecondhand.marketplace.user.service;

import com.tinysecondhand.marketplace.common.error.BusinessException;
import com.tinysecondhand.marketplace.common.error.ErrorCode;
import com.tinysecondhand.marketplace.user.dto.UserDtos;
import com.tinysecondhand.marketplace.user.entity.User;
import com.tinysecondhand.marketplace.user.entity.UserBlock;
import com.tinysecondhand.marketplace.user.entity.UserProfile;
import com.tinysecondhand.marketplace.user.repository.UserBlockRepository;
import com.tinysecondhand.marketplace.user.repository.UserProfileRepository;
import com.tinysecondhand.marketplace.user.repository.UserRepository;
import com.tinysecondhand.marketplace.storage.ImageUploadService;
import com.tinysecondhand.marketplace.common.security.UserSessionService;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
public class UserService {
    private final UserRepository users;
    private final UserProfileRepository profiles;
    private final UserBlockRepository blocks;
    private final ImageUploadService uploads;
    private final UserSessionService sessions;

    public UserService(
            UserRepository users,
            UserProfileRepository profiles,
            UserBlockRepository blocks,
            ImageUploadService uploads,
            UserSessionService sessions) {
        this.users = users;
        this.profiles = profiles;
        this.blocks = blocks;
        this.uploads = uploads;
        this.sessions = sessions;
    }

    @Transactional(readOnly = true)
    public UserDtos.ProfileResponse profile(Long userId) {
        User user = requireUser(userId);
        UserProfile profile = profiles.findById(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));
        return map(user, profile);
    }

    @Transactional
    public UserDtos.ProfileResponse update(Long userId, UserDtos.ProfileUpdateRequest request) {
        User user = requireUser(userId);
        if (request.nickname() != null
                && !request.nickname().equalsIgnoreCase(user.getNickname())
                && users.existsByNicknameIgnoreCase(request.nickname())) {
            throw new BusinessException(ErrorCode.DUPLICATE_RESOURCE);
        }
        if (request.nickname() != null) {
            user.updatePublicProfile(request.nickname());
        }
        UserProfile profile = profiles.findById(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));
        profile.update(request.bio(), request.region(), request.latitude(), request.longitude());
        return map(user, profile);
    }

    @Transactional
    public UserDtos.ProfileResponse updateProfileImage(Long userId, MultipartFile file) {
        User user = requireUser(userId);
        UserProfile profile = profiles.findById(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));
        ImageUploadService.UploadedImage stored = uploads.upload(file);
        uploads.delete(stored.key(), null);
        String previous = profile.getProfileImageUrl();
        profile.updateImage(stored.thumbnailUrl());
        if (previous != null && previous.startsWith("/api/files/")) {
            uploads.delete(previous.substring(previous.lastIndexOf('/') + 1), null);
        }
        return map(user, profile);
    }

    @Transactional
    public void block(Long blockerId, Long blockedId) {
        if (blockerId.equals(blockedId)) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST);
        }
        if (blocks.existsByBlockerIdAndBlockedId(blockerId, blockedId)) {
            return;
        }
        blocks.save(new UserBlock(requireUser(blockerId), requireUser(blockedId)));
    }

    @Transactional
    public void unblock(Long blockerId, Long blockedId) {
        blocks.findByBlockerIdAndBlockedId(blockerId, blockedId).ifPresent(blocks::delete);
    }

    @Transactional(readOnly = true)
    public List<UserDtos.BlockedUserResponse> blockedUsers(Long userId) {
        return blocks.findAllByBlockerIdOrderByCreatedAtDesc(userId).stream()
                .map(block -> new UserDtos.BlockedUserResponse(
                        block.getBlocked().getId(),
                        block.getBlocked().getNickname(),
                        block.getCreatedAt()))
                .toList();
    }

    @Transactional
    public void withdraw(Long userId) {
        User user = requireUser(userId);
        String principalName = user.getLoginId();
        user.withdraw();
        sessions.revokeAllAfterCommit(principalName);
    }

    public boolean isBlockedEitherWay(Long first, Long second) {
        return blocks.existsByBlockerIdAndBlockedIdOrBlockerIdAndBlockedId(
                first, second, second, first);
    }

    private User requireUser(Long id) {
        return users.findById(id).orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));
    }

    private UserDtos.ProfileResponse map(User user, UserProfile profile) {
        return new UserDtos.ProfileResponse(
                user.getId(),
                user.getNickname(),
                profile.getBio(),
                profile.getRegion(),
                profile.getProfileImageUrl(),
                profile.getAverageRating(),
                profile.getReviewCount(),
                user.getCreatedAt());
    }
}
