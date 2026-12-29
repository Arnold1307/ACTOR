package com.actor.shared.service;

import com.actor.shared.config.UploadConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Service
public class FileStorageService {

    private static final Logger log = LoggerFactory.getLogger(FileStorageService.class);
    private static final Set<String> ALLOWED_TYPES = Set.of("image/jpeg", "image/png", "image/webp", "image/gif");
    private static final Set<String> ALLOWED_DOC_TYPES = Set.of(
            "application/pdf", "text/plain", "text/markdown",
            "application/msword",
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
    );
    private static final long MAX_SIZE = 5 * 1024 * 1024; // 5 MB
    private static final long MAX_DOC_SIZE = 20 * 1024 * 1024; // 20 MB

    private final Path uploadDir;
    private final ClamAvService clamAvService;

    public FileStorageService(UploadConfig config, ClamAvService clamAvService) throws IOException {
        this.uploadDir = Paths.get(config.getDir()).toAbsolutePath().normalize();
        this.clamAvService = clamAvService;
        Files.createDirectories(this.uploadDir);
    }

    public String store(MultipartFile file, String prefix) throws IOException {
        if (file.isEmpty()) throw new IllegalArgumentException("File is empty");
        if (file.getSize() > MAX_SIZE) throw new IllegalArgumentException("File exceeds 5 MB limit");

        String contentType = file.getContentType();
        if (contentType == null || !ALLOWED_TYPES.contains(contentType)) {
            throw new IllegalArgumentException("Only JPEG, PNG, WebP and GIF images are allowed");
        }

        scanForVirus(file.getBytes(), file.getOriginalFilename());

        String ext = switch (contentType) {
            case "image/jpeg" -> ".jpg";
            case "image/png" -> ".png";
            case "image/webp" -> ".webp";
            default -> ".gif";
        };

        String filename = prefix + "-" + UUID.randomUUID() + ext;
        Path target = uploadDir.resolve(filename);
        Files.copy(file.getInputStream(), target, StandardCopyOption.REPLACE_EXISTING);
        log.info("Stored file: {}", filename);
        return "/uploads/" + filename;
    }

    public String storeDocument(MultipartFile file, String prefix) throws IOException {
        if (file.isEmpty()) throw new IllegalArgumentException("File is empty");
        if (file.getSize() > MAX_DOC_SIZE) throw new IllegalArgumentException("File exceeds 20 MB limit");

        String contentType = resolveDocContentType(file);
        if (contentType == null || !ALLOWED_DOC_TYPES.contains(contentType)) {
            throw new IllegalArgumentException("Allowed formats: PDF, TXT, MD, DOC, DOCX");
        }

        scanForVirus(file.getBytes(), file.getOriginalFilename());

        String ext = switch (contentType) {
            case "application/pdf" -> ".pdf";
            case "text/plain" -> ".txt";
            case "text/markdown" -> ".md";
            case "application/msword" -> ".doc";
            default -> ".docx";
        };

        String filename = prefix + "-" + UUID.randomUUID() + ext;
        Path target = uploadDir.resolve(filename);
        Files.copy(file.getInputStream(), target, StandardCopyOption.REPLACE_EXISTING);
        log.info("Stored document: {}", filename);
        return "/uploads/" + filename;
    }

    private void scanForVirus(byte[] data, String filename) {
        ClamAvService.ScanResult result = clamAvService.scan(data);
        if (result == ClamAvService.ScanResult.INFECTED) {
            log.warn("Virus detected in upload: {}", filename);
            throw new IllegalArgumentException("File rejected: virus detected");
        }
    }

    private String resolveDocContentType(MultipartFile file) {
        String ct = file.getContentType();
        if (ct != null && ALLOWED_DOC_TYPES.contains(ct)) return ct;
        String name = file.getOriginalFilename();
        if (name != null) {
            String lower = name.toLowerCase();
            if (lower.endsWith(".md") || lower.endsWith(".markdown")) return "text/markdown";
            if (lower.endsWith(".txt")) return "text/plain";
            if (lower.endsWith(".pdf")) return "application/pdf";
            if (lower.endsWith(".doc")) return "application/msword";
            if (lower.endsWith(".docx")) return "application/vnd.openxmlformats-officedocument.wordprocessingml.document";
        }
        return ct;
    }

    public Path resolve(String filename) {
        String clean = StringUtils.cleanPath(filename);
        if (clean.contains("..")) throw new IllegalArgumentException("Invalid filename");
        return uploadDir.resolve(clean);
    }

    public void deleteDocument(String fileUrl) {
        if (fileUrl == null || fileUrl.isBlank()) return;
        String filename = fileUrl.substring(fileUrl.lastIndexOf('/') + 1);
        if (!filename.startsWith("doc-")) {
            throw new IllegalArgumentException("Invalid document filename");
        }
        try {
            Files.deleteIfExists(resolve(filename));
        } catch (IOException e) {
            log.error("Failed to delete stored document {}", filename, e);
        }
    }

    /**
     * Content-Type anhand der Dateiendung. Unbekannte Endungen bekommen
     * application/octet-stream, damit der Browser nichts interpretiert.
     */
    public static MediaType contentTypeFor(String filename) {
        String lower = filename.toLowerCase(Locale.ROOT);
        String type = lower.endsWith(".png") ? "image/png"
                : lower.endsWith(".gif") ? "image/gif"
                : lower.endsWith(".webp") ? "image/webp"
                : lower.endsWith(".jpg") || lower.endsWith(".jpeg") ? "image/jpeg"
                : lower.endsWith(".pdf") ? "application/pdf"
                : lower.endsWith(".txt") ? "text/plain"
                : lower.endsWith(".md") ? "text/markdown"
                : lower.endsWith(".docx") ? "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
                : lower.endsWith(".doc") ? "application/msword"
                : "application/octet-stream";
        return MediaType.parseMediaType(type);
    }
}
