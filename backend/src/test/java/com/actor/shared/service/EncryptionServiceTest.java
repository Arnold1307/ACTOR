package com.actor.shared.service;

import com.actor.shared.config.EncryptionConfig;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EncryptionServiceTest {

    private static final String RAW_KEY = "0123456789abcdef0123456789abcdef";

    @Test
    void encryptAndDecrypt_roundTripsUtf8Plaintext() {
        EncryptionService service = serviceWithKey(RAW_KEY);
        String plaintext = "private token – 日本語 🔐";

        assertThat(service.decrypt(service.encrypt(plaintext))).isEqualTo(plaintext);
    }

    @Test
    void encrypt_usesDifferentRandomIvForEachCiphertext() {
        EncryptionService service = serviceWithKey(RAW_KEY);

        assertThat(service.encrypt("same plaintext")).isNotEqualTo(service.encrypt("same plaintext"));
    }

    @Test
    void decrypt_rejectsTamperedCiphertext() {
        EncryptionService service = serviceWithKey(RAW_KEY);
        byte[] ciphertext = Base64.getDecoder().decode(service.encrypt("secret"));
        ciphertext[ciphertext.length - 1] ^= 1;

        assertThatThrownBy(() -> service.decrypt(Base64.getEncoder().encodeToString(ciphertext)))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("Decryption failed");
    }

    @Test
    void acceptsHexEncodedAes256Key() {
        EncryptionService service = serviceWithKey("00112233445566778899aabbccddeeff00112233445566778899aabbccddeeff");

        assertThat(service.decrypt(service.encrypt("hex key"))).isEqualTo("hex key");
    }

    @Test
    void encryptionConfigRejectsTooShortKey() {
        EncryptionConfig config = new EncryptionConfig();

        assertThatThrownBy(() -> config.setEncryptionKey("too-short"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("ENCRYPTION_KEY");
    }

    private EncryptionService serviceWithKey(String key) {
        EncryptionConfig config = new EncryptionConfig();
        config.setEncryptionKey(key);
        return new EncryptionService(config);
    }
}
