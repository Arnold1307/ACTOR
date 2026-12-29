package com.actor.shared.health;

import com.actor.identity.user.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.sql.DataSource;
import java.sql.Connection;

@RestController
@RequestMapping("/api/v1/health")
public class HealthController {

    private static final Logger log = LoggerFactory.getLogger(HealthController.class);

    private final DataSource dataSource;
    private final UserRepository userRepository;

    public HealthController(DataSource dataSource, UserRepository userRepository) {
        this.dataSource = dataSource;
        this.userRepository = userRepository;
    }

    @GetMapping("/ping")
    public java.util.Map<String, Boolean> ping() {
        return java.util.Map.of("ok", true);
    }

    @GetMapping("/status")
    public HealthStatusDto status(Authentication authentication) {
        boolean dbOk = checkDb();
        boolean llmConfigured = false;
        if (authentication != null && authentication.isAuthenticated()) {
            try {
                llmConfigured = userRepository.findByEmail(authentication.getName())
                        .map(u -> u.getOpenrouterApiKey() != null && !u.getOpenrouterApiKey().isBlank())
                        .orElse(false);
            } catch (Exception e) {
                log.debug("LLM key check failed: {}", e.getMessage());
            }
        }
        return new HealthStatusDto(true, dbOk, llmConfigured);
    }

    private boolean checkDb() {
        try (Connection conn = dataSource.getConnection()) {
            return conn.isValid(2);
        } catch (Exception e) {
            log.warn("DB health check failed: {}", e.getMessage());
            return false;
        }
    }
}
