package com.actor.identity.user;

import com.actor.team.TeamDto;
import com.actor.identity.user.UpdateUserRequest;
import com.actor.identity.user.UpdateLlmSettingsRequest;
import com.actor.identity.user.UserDto;
import com.actor.identity.user.LlmPreviewDto;
import com.actor.shared.service.FileStorageService;
import com.actor.identity.user.UserService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/users")
public class UserController {

    private final UserService userService;
    private final FileStorageService fileStorageService;

    public UserController(UserService userService, FileStorageService fileStorageService) {
        this.userService = userService;
        this.fileStorageService = fileStorageService;
    }

    @GetMapping("/me")
    public UserDto me(Authentication auth) {
        return userService.getMe((UUID) auth.getPrincipal());
    }

    @PutMapping("/me")
    public UserDto updateMe(@Valid @RequestBody UpdateUserRequest req, Authentication auth) {
        return userService.updateMe((UUID) auth.getPrincipal(), req);
    }

    @GetMapping("/me/teams")
    public List<TeamDto> myTeams(Authentication auth) {
        return userService.getMyTeams((UUID) auth.getPrincipal());
    }

    @PostMapping("/me/logo")
    public UserDto uploadLogo(@RequestParam("file") MultipartFile file, Authentication auth) throws Exception {
        String logoUrl = fileStorageService.store(file, "user-" + auth.getPrincipal());
        return userService.updateLogo((UUID) auth.getPrincipal(), logoUrl);
    }

    @PutMapping("/me/llm-settings")
    public UserDto updateLlmSettings(@RequestBody UpdateLlmSettingsRequest req, Authentication auth) {
        return userService.updateLlmSettings((UUID) auth.getPrincipal(), req);
    }

    @GetMapping("/me/llm-preview")
    public ResponseEntity<LlmPreviewDto> llmPreview(Authentication auth) {
        LlmPreviewDto preview = userService.getLlmPreview((UUID) auth.getPrincipal());
        return preview != null ? ResponseEntity.ok(preview) : ResponseEntity.noContent().build();
    }

    @GetMapping("/me/absences")
    public List<UserAbsenceDto> getMyAbsences(Authentication auth) {
        return userService.getMyAbsences((UUID) auth.getPrincipal());
    }

    @PostMapping("/me/absences")
    public UserAbsenceDto createAbsence(@Valid @RequestBody CreateAbsenceRequest req, Authentication auth) {
        return userService.createAbsence((UUID) auth.getPrincipal(), req);
    }

    @DeleteMapping("/me/absences/{absenceId}")
    public ResponseEntity<Void> deleteAbsence(@PathVariable UUID absenceId, Authentication auth) {
        userService.deleteAbsence((UUID) auth.getPrincipal(), absenceId);
        return ResponseEntity.noContent().build();
    }
}
