package com.digilocker.backend.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "shared_links")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class SharedLink {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String token;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "document_id", nullable = false)
    private Document document;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "shared_by", nullable = false)
    private User sharedBy;

    @Column(name = "recipient_email")
    private String recipientEmail; // OTP-protected: only this email can access

    @Column(name = "otp_verified", columnDefinition = "boolean default false")
    private Boolean otpVerified = false; // Has recipient verified via OTP?

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    @Column(name = "created_at")
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "access_count", columnDefinition = "int default 0")
    private Integer accessCount = 0;

    @Column(name = "last_accessed_at")
    private LocalDateTime lastAccessedAt;

    @Column(name = "last_accessed_ip")
    private String lastAccessedIp;

    public boolean isExpired() {
        return LocalDateTime.now().isAfter(expiresAt);
    }

    public boolean isOtpProtected() {
        return recipientEmail != null && !recipientEmail.isEmpty();
    }

    public boolean isOtpVerified() {
        return Boolean.TRUE.equals(otpVerified);
    }

    public int getAccessCountValue() {
        return accessCount != null ? accessCount : 0;
    }
}
