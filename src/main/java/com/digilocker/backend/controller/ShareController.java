package com.digilocker.backend.controller;

import com.digilocker.backend.entity.Document;
import com.digilocker.backend.entity.SharedLink;
import com.digilocker.backend.entity.User;
import com.digilocker.backend.service.ShareService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class ShareController {

    private final ShareService shareService;

    @Value("${app.frontend.url}")
    private String frontendUrl;

    // Create a share link (authenticated) — now supports OTP-protected sharing
    @PostMapping("/documents/{id}/share")
    public ResponseEntity<?> createShareLink(
            @PathVariable Long id,
            @RequestParam(defaultValue = "24") int expiryHours,
            @RequestParam(value = "recipientEmail", required = false) String recipientEmail,
            @AuthenticationPrincipal User user) {
        try {
            SharedLink link = shareService.createShareLink(id, user.getId(), expiryHours, recipientEmail);
            Map<String, Object> response = new HashMap<>();
            response.put("shareToken", link.getToken());
            response.put("shareUrl", frontendUrl + "/shared/" + link.getToken());
            response.put("expiresAt", link.getExpiresAt().toString());
            response.put("otpProtected", link.isOtpProtected());
            if (link.isOtpProtected()) {
                response.put("recipientEmail", link.getRecipientEmail());
                response.put("message", "Share link created! OTP sent to " + link.getRecipientEmail());
            } else {
                response.put("message", "Share link created successfully");
            }
            return ResponseEntity.ok(response);
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    // Check share link info (public - tells frontend if OTP is needed)
    @GetMapping("/shared/{token}/info")
    public ResponseEntity<?> getShareLinkInfo(@PathVariable String token) {
        try {
            SharedLink link = shareService.getLinkInfo(token);
            if (link.isExpired()) {
                return ResponseEntity.badRequest().body(Map.of("error", "This share link has expired"));
            }
            Map<String, Object> info = new HashMap<>();
            info.put("otpProtected", link.isOtpProtected());
            info.put("otpVerified", link.isOtpVerified());
            info.put("expiresAt", link.getExpiresAt().toString());
            if (link.isOtpProtected()) {
                // Mask email: m***@gmail.com
                String email = link.getRecipientEmail();
                String masked = email.charAt(0) + "***" + email.substring(email.indexOf('@'));
                info.put("recipientEmailMasked", masked);
            }
            return ResponseEntity.ok(info);
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    // Verify OTP for protected share link (public)
    @PostMapping("/shared/{token}/verify-otp")
    public ResponseEntity<?> verifyShareOtp(
            @PathVariable String token,
            @RequestBody Map<String, String> body) {
        try {
            String otp = body.get("otp");
            if (otp == null || otp.isEmpty()) {
                return ResponseEntity.badRequest().body(Map.of("error", "OTP is required"));
            }
            shareService.verifyShareOtp(token, otp);
            return ResponseEntity.ok(Map.of("message", "OTP verified successfully", "verified", true));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage(), "verified", false));
        }
    }

    // Resend OTP for protected share link (public)
    @PostMapping("/shared/{token}/resend-otp")
    public ResponseEntity<?> resendShareOtp(@PathVariable String token) {
        try {
            shareService.resendShareOtp(token);
            return ResponseEntity.ok(Map.of("message", "OTP resent successfully"));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    // Access shared document (public - no auth required)
    @GetMapping("/shared/{token}")
    public ResponseEntity<?> getSharedDocumentInfo(
            @PathVariable String token,
            HttpServletRequest request) {
        try {
            Document document = shareService.accessSharedDocument(token, request);
            Map<String, Object> response = new HashMap<>();
            response.put("title", document.getTitle());
            response.put("type", document.getType());
            response.put("fileName", document.getFileName());
            response.put("fileType", document.getFileType());
            response.put("fileSize", document.getFileSize());
            response.put("sharedBy", document.getUser().getName());
            return ResponseEntity.ok(response);
        } catch (RuntimeException e) {
            String message = e.getMessage();
            // If OTP is required, return a specific response
            if (message.startsWith("OTP_REQUIRED:")) {
                String email = message.substring("OTP_REQUIRED:".length());
                String masked = email.charAt(0) + "***" + email.substring(email.indexOf('@'));
                return ResponseEntity.status(403).body(Map.of(
                        "error", "OTP verification required",
                        "otpRequired", true,
                        "recipientEmailMasked", masked
                ));
            }
            return ResponseEntity.badRequest().body(Map.of("error", message));
        }
    }

    // Download shared document (public - no auth required)
    @GetMapping("/shared/{token}/download")
    public ResponseEntity<?> downloadSharedDocument(
            @PathVariable String token,
            HttpServletRequest request) {
        try {
            Document document = shareService.accessSharedDocument(token, request);
            Path filePath = Paths.get(document.getFilePath());
            Resource resource = new UrlResource(filePath.toUri());

            if (!resource.exists()) {
                return ResponseEntity.notFound().build();
            }

            return ResponseEntity.ok()
                    .contentType(MediaType.parseMediaType(document.getFileType()))
                    .header(HttpHeaders.CONTENT_DISPOSITION,
                            "attachment; filename=\"" + document.getFileName() + "\"")
                    .body(resource);
        } catch (RuntimeException e) {
            String message = e.getMessage();
            if (message.startsWith("OTP_REQUIRED:")) {
                return ResponseEntity.status(403).body(Map.of(
                        "error", "OTP verification required before downloading",
                        "otpRequired", true
                ));
            }
            return ResponseEntity.badRequest().body(Map.of("error", message));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", "Failed to download file"));
        }
    }
}
