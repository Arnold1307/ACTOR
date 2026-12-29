package com.actor.shared.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConfigurationProperties(prefix = "actor.security")
public class EncryptionConfig {

    private String encryptionKey;

    public String getEncryptionKey() { return encryptionKey; }
    public void setEncryptionKey(String encryptionKey) {
        if (encryptionKey != null && encryptionKey.length() < 32) {
            throw new IllegalArgumentException(
                "ENCRYPTION_KEY must be a 64-char hex string (AES-256) or at least 32 UTF-8 characters");
        }
        this.encryptionKey = encryptionKey;
    }
}
