package com.digilocker.backend.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class DocumentResponse {
    private Long id;
    private String title;
    private String type;
    private String fileName;
    private String fileType;
    private Long fileSize;
    private String uploadedAt;
    private String validUntil;       // Document expiry date (nullable)
    private String validityStatus;   // "valid", "expiring_soon", "expired", "no_expiry"
}
