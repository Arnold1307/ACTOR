package com.actor.shared.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConfigurationProperties(prefix = "actor.security")
public class JwtConfig {

    private String jwtSecret;
    private long jwtExpiryHours = 8;

    public String getJwtSecret() { return jwtSecret; }
    public void setJwtSecret(String jwtSecret) {
        if (jwtSecret != null && jwtSecret.length() < 32) {
            throw new IllegalArgumentException("JWT_SECRET must be at least 256 bits (32 characters)");
        }
        this.jwtSecret = jwtSecret;
    }

    public long getJwtExpiryHours() { return jwtExpiryHours; }
    public void setJwtExpiryHours(long jwtExpiryHours) { this.jwtExpiryHours = jwtExpiryHours; }
}
