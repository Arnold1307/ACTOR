package com.actor.identity.user;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin/users")
@PreAuthorize("hasRole('ADMIN')")
public class AdminUserController {

    private final UserService userService;

    public AdminUserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping
    public List<AdminUserDto> getAllUsers() {
        return userService.getAllUsersForAdmin();
    }

    @GetMapping("/{userId}")
    public AdminUserDto getUser(@PathVariable UUID userId) {
        return userService.getAdminUserById(userId);
    }

    @PutMapping("/{userId}/llm-settings")
    public ResponseEntity<Void> setLlmSettings(@PathVariable UUID userId,
                                               @RequestBody SetLlmSettingsRequest req) {
        userService.setLlmSettingsForUser(userId, req);
        return ResponseEntity.noContent().build();
    }
}
