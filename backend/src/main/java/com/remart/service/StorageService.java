package com.remart.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.UUID;

@Service
public class StorageService {

    private final Path uploadRoot;

    public StorageService(@Value("${remart.upload-dir:./uploads}") String uploadDir) throws IOException {
        this.uploadRoot = Paths.get(uploadDir).toAbsolutePath().normalize();
        Files.createDirectories(this.uploadRoot);
    }

    public String saveFile(MultipartFile file) throws IOException {
        String originalName = file.getOriginalFilename();
        String ext = ".jpg";
        if (originalName != null && originalName.contains(".")) {
            ext = originalName.substring(originalName.lastIndexOf(".")).replaceAll("[^a-zA-Z0-9.]", "");
            if (ext.isEmpty()) ext = ".jpg";
        }
        String filename = UUID.randomUUID() + ext;
        Path target = this.uploadRoot.resolve(filename);
        Files.copy(file.getInputStream(), target);
        return "/cdn/" + filename;
    }

    public Path resolveFile(String filename) {
        String safeName = Paths.get(filename).getFileName().toString();
        return this.uploadRoot.resolve(safeName).normalize();
    }
}
