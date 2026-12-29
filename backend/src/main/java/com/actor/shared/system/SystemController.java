package com.actor.shared.system;

import com.actor.identity.auth.AuthResponse;
import com.actor.identity.auth.AuthService;
import com.actor.identity.auth.SetupRequest;
import com.actor.identity.user.UserRepository;
import com.actor.identity.user.UserRole;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/system")
public class SystemController {

    private final UserRepository userRepository;
    private final AuthService authService;

    public SystemController(UserRepository userRepository, AuthService authService) {
        this.userRepository = userRepository;
        this.authService = authService;
    }

    @GetMapping("/setup-status")
    public SetupStatusDto setupStatus() {
        boolean adminExists = userRepository.existsByRole(UserRole.ADMIN);
        return new SetupStatusDto(adminExists);
    }

    @PostMapping("/setup")
    public ResponseEntity<AuthResponse> setup(@Valid @RequestBody SetupRequest req) {
        AuthResponse response = authService.setupAdmin(req);
        return ResponseEntity.ok(response);
    }
}
