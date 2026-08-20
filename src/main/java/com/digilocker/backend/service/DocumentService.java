package com.digilocker.backend.service;

import com.digilocker.backend.dto.DocumentResponse;
import com.digilocker.backend.entity.Document;
import com.digilocker.backend.entity.User;
import com.digilocker.backend.repository.DocumentRepository;
import com.digilocker.backend.repository.SharedLinkRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class DocumentService {

    private final DocumentRepository documentRepository;
    private final SharedLinkRepository sharedLinkRepository;

    @Value("${file.upload-dir:uploads}")
    private String uploadDir;

    public DocumentResponse uploadDocument(MultipartFile file, String title, String type, String validUntil, User user) throws IOException {
        // Create upload directory if it doesn't exist
        Path uploadPath = Paths.get(uploadDir);
        if (!Files.exists(uploadPath)) {
            Files.createDirectories(uploadPath);
        }

        // Generate unique file name to avoid conflicts
        String uniqueFileName = UUID.randomUUID() + "_" + file.getOriginalFilename();
        Path filePath = uploadPath.resolve(uniqueFileName);

        // Save file to disk
        Files.copy(file.getInputStream(), filePath, StandardCopyOption.REPLACE_EXISTING);

        // Save metadata to database
        Document document = new Document();
        document.setTitle(title);
        document.setType(type);
        document.setFileName(file.getOriginalFilename());
        document.setFileType(file.getContentType());
        document.setFileSize(file.getSize());
        document.setFilePath(filePath.toString());
        document.setUser(user);

        // Set document validity date if provided
        if (validUntil != null && !validUntil.isEmpty()) {
            LocalDate expiryDate = LocalDate.parse(validUntil);
            if (expiryDate.isBefore(LocalDate.now())) {
                throw new IOException("Valid until date cannot be in the past");
            }
            document.setValidUntil(expiryDate);
        }

        Document saved = documentRepository.save(document);

        return toResponse(saved);
    }

    public List<DocumentResponse> getUserDocuments(Long userId) {
        List<Document> documents = documentRepository.findByUserId(userId);
        return documents.stream().map(this::toResponse).collect(Collectors.toList());
    }

    public List<DocumentResponse> getUserDocumentsByType(Long userId, String type) {
        List<Document> documents = documentRepository.findByUserIdAndType(userId, type);
        return documents.stream().map(this::toResponse).collect(Collectors.toList());
    }

    public Document getDocumentById(Long id) {
        return documentRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Document not found"));
    }

    public void deleteDocument(Long id, Long userId) {
        Document document = documentRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Document not found"));

        // Ensure user owns this document
        if (!document.getUser().getId().equals(userId)) {
            throw new RuntimeException("Unauthorized to delete this document");
        }

        // Delete related shared links first (foreign key constraint)
        sharedLinkRepository.deleteAll(sharedLinkRepository.findByDocumentId(id));

        // Delete file from disk
        try {
            Files.deleteIfExists(Paths.get(document.getFilePath()));
        } catch (IOException e) {
            // Log error but continue with DB deletion
        }

        documentRepository.delete(document);
    }

    private DocumentResponse toResponse(Document doc) {
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("dd MMM yyyy");
        return new DocumentResponse(
                doc.getId(),
                doc.getTitle(),
                doc.getType(),
                doc.getFileName(),
                doc.getFileType(),
                doc.getFileSize(),
                doc.getUploadedAt().format(formatter),
                doc.getValidUntil() != null ? doc.getValidUntil().toString() : null,
                doc.getValidityStatus()
        );
    }
}
