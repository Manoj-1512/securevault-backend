package com.digilocker.backend.service;

import com.digilocker.backend.entity.OtpRecord;
import com.digilocker.backend.repository.OtpRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Random;

@Service
@RequiredArgsConstructor
public class OtpService {

    private final OtpRepository otpRepository;
    private final JavaMailSender mailSender;

    public void sendOtp(String email) {
        // Generate 6-digit OTP
        String otp = String.format("%06d", new Random().nextInt(999999));

        // Save to database (expires in 5 minutes)
        OtpRecord record = new OtpRecord();
        record.setEmail(email);
        record.setOtp(otp);
        record.setExpiresAt(LocalDateTime.now().plusMinutes(5));
        otpRepository.save(record);

        // Send email (synchronous — so errors are visible)
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom("manojms1512@gmail.com");
        message.setTo(email);
        message.setSubject("SecureVault - Email Verification OTP");
        message.setText("Your OTP for SecureVault is: " + otp +
                "\n\nThis OTP is valid for 5 minutes." +
                "\n\nIf you did not request this, please ignore this email.");

        mailSender.send(message);
    }

    /**
     * Send OTP specifically for document share access verification.
     * The recipient must enter this OTP to view the shared document.
     */
    public void sendShareOtp(String recipientEmail, String documentTitle) {
        String otp = String.format("%06d", new Random().nextInt(999999));

        OtpRecord record = new OtpRecord();
        record.setEmail(recipientEmail);
        record.setOtp(otp);
        record.setExpiresAt(LocalDateTime.now().plusMinutes(10)); // 10 min for share OTP
        otpRepository.save(record);

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom("manojms1512@gmail.com");
        message.setTo(recipientEmail);
        message.setSubject("SecureVault - Document Access Verification");
        message.setText("Someone shared a document with you: \"" + documentTitle + "\"\n\n" +
                "To access this document, enter the following OTP: " + otp + "\n\n" +
                "This OTP is valid for 10 minutes.\n\n" +
                "If you did not expect this, please ignore this email.\n\n" +
                "— SecureVault | Secure Document Sharing");

        mailSender.send(message);
    }

    public boolean verifyOtp(String email, String otp) {
        OtpRecord record = otpRepository.findTopByEmailOrderByCreatedAtDesc(email)
                .orElseThrow(() -> new RuntimeException("No OTP found for this email. Please request a new one."));

        if (record.isExpired()) {
            throw new RuntimeException("OTP has expired. Please request a new one.");
        }

        if (!record.getOtp().equals(otp)) {
            throw new RuntimeException("Invalid OTP. Please try again.");
        }

        record.setVerified(true);
        otpRepository.save(record);
        return true;
    }

    public boolean isEmailVerified(String email) {
        return otpRepository.findTopByEmailOrderByCreatedAtDesc(email)
                .map(OtpRecord::isVerified)
                .orElse(false);
    }
}
