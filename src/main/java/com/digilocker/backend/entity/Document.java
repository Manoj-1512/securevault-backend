package com.digilocker.backend.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "documents")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Document {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false)
    private String type; // Identity, Education, Finance, etc.

    @Column(nullable = false)
    private String fileName;

    @Column(nullable = false)
    private String fileType; // application/pdf, image/png, etc.

    private Long fileSize;

    @Column(nullable = false)
    private String filePath;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "uploaded_at")
    private LocalDateTime uploadedAt = LocalDateTime.now();

    // Document validity tracking — user can set when a document expires
    @Column(name = "valid_until")
    private LocalDate validUntil; // e.g., passport expiry, license expiry

    /**
     * Returns validity status: "valid", "expiring_soon" (within 30 days), or "expired"
     */
    public String getValidityStatus() {
        if (validUntil == null) return "no_expiry";
        LocalDate now = LocalDate.now();
        if (now.isAfter(validUntil)) return "expired";
        if (now.plusDays(30).isAfter(validUntil)) return "expiring_soon";
        return "valid";
    }
}
