package com.bluemoon.service;

import com.bluemoon.dto.account.ChangePasswordRequest;
import com.bluemoon.dto.account.ProfileResponse;
import com.bluemoon.dto.account.UpdateProfileRequest;
import com.bluemoon.entity.User;
import com.bluemoon.exception.BadRequestException;
import com.bluemoon.exception.DuplicateResourceException;
import com.bluemoon.exception.ResourceNotFoundException;
import com.bluemoon.exception.UnauthorizedException;
import com.bluemoon.repository.UserRepository;
import com.bluemoon.util.BcryptPasswordLength;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
@RequiredArgsConstructor
public class ProfileService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Transactional(readOnly = true)
    public ProfileResponse getProfile(String username) {
        return toProfile(requireActiveUser(userRepository.findByUsername(username)));
    }

    @Transactional
    public ProfileResponse updateProfile(String username, UpdateProfileRequest request) {
        User user = requireActiveUser(userRepository.findForUpdateByUsername(username));

        if (request.email() != null) {
            if (userRepository.existsByEmailAndIdNot(request.email(), user.getId())) {
                throw new DuplicateResourceException("Email đã được sử dụng.");
            }
            user.setEmail(request.email());
        }
        if (request.fullName() != null) {
            user.setFullName(request.fullName());
        }
        if (request.phone() != null) {
            user.setPhone(request.phone());
        }

        return toProfile(user);
    }

    @Transactional
    public void changePassword(String username, ChangePasswordRequest request) {
        User user = requireActiveUser(userRepository.findForUpdateByUsername(username));
        if (BcryptPasswordLength.exceedsLimit(request.currentPassword())
                || !passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new UnauthorizedException("Mật khẩu hiện tại không chính xác.");
        }
        if (BcryptPasswordLength.exceedsLimit(request.newPassword())) {
            throw new BadRequestException("Mật khẩu mới không được vượt quá 72 byte UTF-8.");
        }
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
    }

    private User requireActiveUser(Optional<User> result) {
        User user = result.orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy hồ sơ tài khoản."));
        if (!Boolean.TRUE.equals(user.getIsActive())) {
            throw new UnauthorizedException("Phiên đăng nhập không hợp lệ.");
        }
        return user;
    }

    private ProfileResponse toProfile(User user) {
        return new ProfileResponse(user.getId(), user.getUsername(), user.getFullName(), user.getEmail(), user.getPhone(),
                user.getRole());
    }
}
