package org.paybridge.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.paybridge.domain.User;
import org.paybridge.dto.request.RegisterRequest;
import org.paybridge.exception.BusinessException;
import org.paybridge.exception.ErrorCode;
import org.paybridge.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Transactional(readOnly = true)
    public User findById(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
    }

    @Transactional(readOnly = true)
    public User getProfile(Long requestingUserId, Long targetUserId) {
        if (!requestingUserId.equals(targetUserId)) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED);
        }
        return findById(targetUserId);
    }

    @Transactional(readOnly = true)
    public User findByEmail(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
    }

    @Transactional
    public User register(RegisterRequest request) {
        if (userRepository.existsByEmail(request.getEmail())) {
            throw new BusinessException(ErrorCode.EMAIL_ALREADY_EXISTS);
        }
        return userRepository.save(User.builder()
                .email(request.getEmail())
                .name(request.getName())
                .password(passwordEncoder.encode(request.getPassword()))
                .build());
    }

    @Transactional
    public void deactivate(Long requestingUserId, Long userId) {
        if (!requestingUserId.equals(userId)) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED);
        }
        User user = findById(userId);
        user.deactivate();
        log.info("User deactivated userId={}", userId);
    }
}
