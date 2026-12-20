package com.example.network.service.impl;

import com.example.network.entity.PasswordResetOtp;
import com.example.network.entity.User;
import com.example.network.entity.enums.UserRole;
import com.example.network.entity.request.ForgotPasswordRequest;
import com.example.network.entity.request.ResetPasswordRequest;
import com.example.network.entity.response.ApiMessageResponse;
import com.example.network.exception.AppException;
import com.example.network.exception.code.DomainCode;
import com.example.network.repository.PasswordResetOtpRepository;
import com.example.network.repository.UserRepository;
import com.example.network.service.EmailService;
import com.example.network.service.PasswordResetService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class PasswordResetServiceImpl implements PasswordResetService {

    private final UserRepository userRepository;
    private final PasswordResetOtpRepository passwordResetOtpRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;
    private final SecureRandom secureRandom = new SecureRandom();

    @Transactional
    @Override
    public ApiMessageResponse forgotPassword(ForgotPasswordRequest request) {
        String email = request.getEmail().trim().toLowerCase();
        Optional<User> userOpt = userRepository.findByEmail(email);

        if (userOpt.isEmpty()) {
            log.info("Yêu cầu quên mật khẩu: email {} không tồn tại", email);
            throw new AppException(DomainCode.USER_NOT_FOUND);
        }

        if (userOpt.get().getRole() == UserRole.ADMIN) {
            log.info("Yêu cầu quên mật khẩu bị từ chối vì là ADMIN: {}", email);
            throw new AppException(DomainCode.ADMIN_PASSWORD_RESET_NOT_ALLOWED);
        }

        Optional<PasswordResetOtp> otpOpt = passwordResetOtpRepository.findByEmail(email);
        LocalDateTime now = LocalDateTime.now();

        if (otpOpt.isPresent()) {
            PasswordResetOtp existing = otpOpt.get();
            if (existing.getCreatedAt().isAfter(now.minusSeconds(60))) {
                log.info("Bỏ qua yêu cầu gửi lại OTP cho email {} vì trong vòng 60 giây", email);
                throw new AppException(DomainCode.TOO_MANY_REQUESTS);
            }
        }

        int codeNumber = secureRandom.nextInt(1000000);
        String code = String.format("%06d", codeNumber);
        String codeHash = passwordEncoder.encode(code);
        LocalDateTime expiresAt = now.plusMinutes(10);

        PasswordResetOtp otpRecord = otpOpt.orElseGet(() -> {
            PasswordResetOtp created = new PasswordResetOtp();
            created.setEmail(email);
            return created;
        });

        otpRecord.setCodeHash(codeHash);
        otpRecord.setExpiresAt(expiresAt);
        otpRecord.setCreatedAt(now);
        otpRecord.setAttempts(0);
        passwordResetOtpRepository.save(otpRecord);

        emailService.sendPasswordResetOtp(email, code);

        return new ApiMessageResponse("Mã xác nhận đã được gửi tới email của bạn.");
    }

    @Transactional(noRollbackFor = AppException.class)
    @Override
    public ApiMessageResponse resetPassword(ResetPasswordRequest request) {
        String email = request.getEmail().trim().toLowerCase();
        Optional<PasswordResetOtp> otpOpt = passwordResetOtpRepository.findByEmail(email);

        if (otpOpt.isEmpty()) {
            log.warn("Không tìm thấy OTP cho email {}", email);
            throw new AppException(DomainCode.INVALID_OTP);
        }

        PasswordResetOtp otp = otpOpt.get();

        if (otp.getExpiresAt().isBefore(LocalDateTime.now())) {
            log.warn("Mã OTP của email {} đã hết hạn", email);
            passwordResetOtpRepository.delete(otp);
            throw new AppException(DomainCode.INVALID_OTP);
        }

        if (otp.getAttempts() >= 5) {
            log.warn("Mã OTP của email {} đã nhập sai quá 5 lần, hủy mã", email);
            passwordResetOtpRepository.delete(otp);
            throw new AppException(DomainCode.INVALID_OTP);
        }

        boolean isMatch = passwordEncoder.matches(request.getCode(), otp.getCodeHash());
        if (!isMatch) {
            int newAttempts = otp.getAttempts() + 1;
            otp.setAttempts(newAttempts);
            if (newAttempts >= 5) {
                log.warn("Nhập sai mã OTP lần thứ 5 cho email {}, hủy mã", email);
                passwordResetOtpRepository.delete(otp);
            } else {
                log.warn("Nhập sai mã OTP lần thứ {} cho email {}", newAttempts, email);
                passwordResetOtpRepository.save(otp);
            }
            throw new AppException(DomainCode.INVALID_OTP);
        }

        Optional<User> userOpt = userRepository.findByEmail(email);
        if (userOpt.isEmpty()) {
            passwordResetOtpRepository.delete(otp);
            throw new AppException(DomainCode.INVALID_OTP);
        }

        User user = userOpt.get();
        user.setPassword(passwordEncoder.encode(request.getNewPassword()));
        userRepository.save(user);

        passwordResetOtpRepository.delete(otp);
        log.info("Đặt lại mật khẩu thành công cho tài khoản có email {}", email);

        return new ApiMessageResponse("Đặt lại mật khẩu thành công");
    }
}