package com.digilocker.backend.service;

import com.digilocker.backend.entity.Document;
import com.digilocker.backend.entity.SharedLink;
import com.digilocker.backend.entity.User;
import com.digilocker.backend.repository.DocumentRepository;
import com.digilocker.backend.repository.SharedLinkRepository;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ShareService {

    private final SharedLinkRepository sharedLinkRepository;
    private final DocumentRepository documentRepository;
    private final OtpService otpService;

    public SharedLink createShareLink(Long documentId, Long userId, int expiryHours, String recipientEmail) {
        Document document = documentRepository.findById(documentId)
                .orElseThrow(() -> new RuntimeException("Document not found"));

        // Verify ownership
        if (!document.getUser().getId().equals(userId)) {
            throw new RuntimeException("Unauthorized to share this document");
        }

        SharedLink link = new SharedLink();
        link.setToken(UUID.randomUUID().toString());
        link.setDocument(document);
        link.setSharedBy(document.getUser());
        link.setExpiresAt(LocalDateTime.now().plusHours(expiryHours));

        // OTP-protected sharing: set recipient email if provided
        if (recipientEmail != null && !recipientEmail.isEmpty()) {
            link.setRecipientEmail(recipientEmail);
            link.setOtpVerified(false);
            // Try sending OTP — if it fails, still create the link
            try {
                otpService.sendShareOtp(recipientEmail, document.getTitle());
            } catch (Exception e) {
                // Email failed but link is created — user can resend OTP later
            }
        }

        return sharedLinkRepository.save(link);
    }

    public Document accessSharedDocument(String token, HttpServletRequest request) {
        SharedLink link = sharedLinkRepository.findByToken(token)
                .orElseThrow(() -> new RuntimeException("Invalid or expired share link"));

        if (link.isExpired()) {
            throw new RuntimeException("This share link has expired");
        }

        // If OTP-protected, check verification status
        if (link.isOtpProtected() && !link.isOtpVerified()) {
            throw new RuntimeException("OTP_REQUIRED:" + link.getRecipientEmail());
        }

        // Track access: increment count, record time and IP
        link.setAccessCount((link.getAccessCount() != null ? link.getAccessCount() : 0) + 1);
        link.setLastAccessedAt(LocalDateTime.now());
        if (request != null) {
            link.setLastAccessedIp(getClientIp(request));
        }
        sharedLinkRepository.save(link);

        return link.getDocument();
    }

    public void verifyShareOtp(String token, String otp) {
        SharedLink link = sharedLinkRepository.findByToken(token)
                .orElseThrow(() -> new RuntimeException("Invalid share link"));

        if (link.isExpired()) {
            throw new RuntimeException("This share link has expired");
        }

        if (!link.isOtpProtected()) {
            throw new RuntimeException("This link does not require OTP verification");
        }

        // Verify OTP using OtpService
        otpService.verifyOtp(link.getRecipientEmail(), otp);

        // Mark as verified
        link.setOtpVerified(true);
        sharedLinkRepository.save(link);
    }

    public void resendShareOtp(String token) {
        SharedLink link = sharedLinkRepository.findByToken(token)
                .orElseThrow(() -> new RuntimeException("Invalid share link"));

        if (link.isExpired()) {
            throw new RuntimeException("This share link has expired");
        }

        if (!link.isOtpProtected()) {
            throw new RuntimeException("This link does not require OTP verification");
        }

        otpService.sendShareOtp(link.getRecipientEmail(), link.getDocument().getTitle());
    }

    public SharedLink getLinkInfo(String token) {
        return sharedLinkRepository.findByToken(token)
                .orElseThrow(() -> new RuntimeException("Invalid share link"));
    }

    private String getClientIp(HttpServletRequest request) {
        String xForwardedFor = request.getHeader("X-Forwarded-For");
        if (xForwardedFor != null && !xForwardedFor.isEmpty()) {
            return xForwardedFor.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
