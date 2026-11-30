package com.sportcourt.backend.service;

import com.sportcourt.backend.exception.BusinessException;
import com.sportcourt.backend.exception.ServicioPagoException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

@Component
public class PagoEvidenceStorage {
    public static final long MAX_BYTES = 5L * 1024 * 1024;
    private final Path directory;

    public PagoEvidenceStorage(@Value("${SPORTCOURT_PAYMENT_EVIDENCE_DIR:./data/payment-evidence}") String directory) {
        this.directory = Path.of(directory).toAbsolutePath().normalize();
    }

    public StoredEvidence store(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException("Adjunta la imagen del comprobante de Yape");
        }
        if (file.getSize() > MAX_BYTES) {
            throw new BusinessException("La imagen del comprobante no puede superar 5 MB");
        }
        try {
            byte[] content = file.getBytes();
            String contentType = detectImageType(content);
            String key = UUID.randomUUID().toString() + (contentType.equals("image/png") ? ".png" : ".jpg");
            Files.createDirectories(directory);
            Files.write(directory.resolve(key), content);
            return new StoredEvidence(key, contentType);
        } catch (IOException ex) {
            throw new ServicioPagoException("No se pudo guardar la imagen del comprobante.", ex);
        }
    }

    public byte[] read(String key) {
        Path file = resolve(key);
        try {
            return Files.readAllBytes(file);
        } catch (IOException ex) {
            throw new ServicioPagoException("No se pudo leer la imagen del comprobante.", ex);
        }
    }

    public void delete(String key) {
        try {
            Files.deleteIfExists(resolve(key));
        } catch (IOException ex) {
            throw new ServicioPagoException("No se pudo limpiar la imagen del comprobante.", ex);
        }
    }

    private Path resolve(String key) {
        if (key == null || !key.matches("[0-9a-fA-F-]{36}\\.(png|jpg)")) {
            throw new BusinessException("Referencia de comprobante no válida");
        }
        Path path = directory.resolve(key).normalize();
        if (!path.getParent().equals(directory)) {
            throw new BusinessException("Referencia de comprobante no válida");
        }
        return path;
    }

    private String detectImageType(byte[] content) {
        boolean png = content.length >= 8
                && content[0] == (byte) 0x89 && content[1] == 0x50
                && content[2] == 0x4e && content[3] == 0x47
                && content[4] == 0x0d && content[5] == 0x0a
                && content[6] == 0x1a && content[7] == 0x0a;
        boolean jpeg = content.length >= 3
                && content[0] == (byte) 0xff && content[1] == (byte) 0xd8
                && content[2] == (byte) 0xff;
        if (png) return "image/png";
        if (jpeg) return "image/jpeg";
        throw new BusinessException("El comprobante debe ser una imagen PNG o JPEG válida");
    }

    public record StoredEvidence(String key, String contentType) { }
}
