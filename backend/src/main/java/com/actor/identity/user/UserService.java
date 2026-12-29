package com.actor.identity.user;

import com.actor.identity.user.User;
import com.actor.team.TeamDto;
import com.actor.identity.user.UpdateUserRequest;
import com.actor.identity.user.UpdateLlmSettingsRequest;
import com.actor.identity.user.UserDto;
import com.actor.identity.user.AdminUserDto;
import com.actor.identity.user.LlmPreviewDto;
import com.actor.identity.user.SetLlmSettingsRequest;
import com.actor.shared.exception.ResourceNotFoundException;
import com.actor.shared.exception.UnauthorizedException;
import com.actor.shared.service.EncryptionService;
import com.actor.team.TeamRepository;
import com.actor.identity.user.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final TeamRepository teamRepository;
    private final EncryptionService encryptionService;
    private final UserAbsenceRepository userAbsenceRepository;

    public UserService(UserRepository userRepository, TeamRepository teamRepository,
                       EncryptionService encryptionService,
                       UserAbsenceRepository userAbsenceRepository) {
        this.userRepository = userRepository;
        this.teamRepository = teamRepository;
        this.encryptionService = encryptionService;
        this.userAbsenceRepository = userAbsenceRepository;
    }

    @Transactional(readOnly = true)
    public UserDto getMe(UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        return toUserDto(user);
    }

    @Transactional
    public UserDto updateMe(UUID userId, UpdateUserRequest req) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        if (req.username() != null) user.setUsername(req.username());
        return toUserDto(userRepository.save(user));
    }

    @Transactional(readOnly = true)
    public List<TeamDto> getMyTeams(UUID userId) {
        return teamRepository.findByMembersId(userId).stream()
                .map(t -> new TeamDto(t.getId(), t.getName(), t.getLogoUrl()))
                .toList();
    }

    @Transactional
    public UserDto updateLogo(UUID userId, String logoUrl) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        user.setLogoUrl(logoUrl);
        return toUserDto(userRepository.save(user));
    }

    @Transactional
    public UserDto updateLlmSettings(UUID userId, UpdateLlmSettingsRequest req) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        if (req.apiKey() != null && !req.apiKey().isBlank()) {
            user.setOpenrouterApiKey(encryptionService.encrypt(req.apiKey()));
        } else if (req.apiKey() != null && req.apiKey().isBlank()) {
            user.setOpenrouterApiKey(null);
        }
        if (req.model() != null) {
            user.setLlmModel(req.model().isBlank() ? null : req.model());
        }
        if (req.baseUrl() != null) {
            user.setLlmBaseUrl(req.baseUrl().isBlank() ? null : req.baseUrl());
        }
        return toUserDto(userRepository.save(user));
    }

    @Transactional(readOnly = true)
    public List<AdminUserDto> getAllUsersForAdmin() {
        return userRepository.findByRoleNot(UserRole.ADMIN).stream()
                .map(u -> new AdminUserDto(
                        u.getId(), u.getEmail(), u.getUsername(), u.getRole(), u.getLogoUrl(),
                        u.getOpenrouterApiKey() != null && !u.getOpenrouterApiKey().isBlank(),
                        u.getLlmModel(), u.getLlmBaseUrl(),
                        u.getTeams().stream().map(t -> t.getName()).toList()
                ))
                .toList();
    }

    @Transactional(readOnly = true)
    public AdminUserDto getAdminUserById(UUID userId) {
        User u = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        return new AdminUserDto(
                u.getId(), u.getEmail(), u.getUsername(), u.getRole(), u.getLogoUrl(),
                u.getOpenrouterApiKey() != null && !u.getOpenrouterApiKey().isBlank(),
                u.getLlmModel(), u.getLlmBaseUrl(),
                u.getTeams().stream().map(t -> t.getName()).toList()
        );
    }

    @Transactional
    public void setLlmSettingsForUser(UUID userId, SetLlmSettingsRequest req) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        if (req.apiKey() != null && !req.apiKey().isBlank()) {
            user.setOpenrouterApiKey(encryptionService.encrypt(req.apiKey()));
        } else if (req.apiKey() != null && req.apiKey().isBlank()) {
            user.setOpenrouterApiKey(null);
        }
        if (req.llmModel() != null) {
            user.setLlmModel(req.llmModel().isBlank() ? null : req.llmModel());
        }
        if (req.llmBaseUrl() != null) {
            user.setLlmBaseUrl(req.llmBaseUrl().isBlank() ? null : req.llmBaseUrl());
        }
        userRepository.save(user);
    }

    @Transactional(readOnly = true)
    public LlmPreviewDto getLlmPreview(UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        String encKey = user.getOpenrouterApiKey();
        if ((encKey == null || encKey.isBlank()) && (user.getLlmModel() == null || user.getLlmModel().isBlank())) {
            return null;
        }
        String maskedKey = null;
        if (encKey != null && !encKey.isBlank()) {
            String raw = encryptionService.decrypt(encKey);
            maskedKey = raw.length() > 4
                    ? "●".repeat(raw.length() - 4) + raw.substring(raw.length() - 4)
                    : "●●●●";
        }
        return new LlmPreviewDto(user.getLlmBaseUrl(), maskedKey, user.getLlmModel());
    }

    @Transactional(readOnly = true)
    public String getLlmApiKey(UUID userId) {
        return userRepository.findById(userId)
                .map(User::getOpenrouterApiKey)
                .filter(k -> k != null && !k.isBlank())
                .map(encryptionService::decrypt)
                .orElse(null);
    }

    @Transactional(readOnly = true)
    public String getLlmModel(UUID userId) {
        return userRepository.findById(userId)
                .map(User::getLlmModel)
                .filter(m -> m != null && !m.isBlank())
                .orElse(null);
    }

    @Transactional(readOnly = true)
    public List<UserAbsenceDto> getMyAbsences(UUID userId) {
        return userAbsenceRepository.findByUserIdOrderByStartDateAsc(userId).stream()
                .map(a -> new UserAbsenceDto(a.getId(), a.getStartDate(), a.getEndDate(), a.getReason()))
                .toList();
    }

    @Transactional
    public UserAbsenceDto createAbsence(UUID userId, CreateAbsenceRequest req) {
        if (req.endDate().isBefore(req.startDate())) {
            throw new IllegalArgumentException("Enddatum darf nicht vor dem Startdatum liegen");
        }
        UserAbsence absence = new UserAbsence();
        absence.setUserId(userId);
        absence.setStartDate(req.startDate());
        absence.setEndDate(req.endDate());
        absence.setReason(req.reason());
        absence = userAbsenceRepository.save(absence);
        return new UserAbsenceDto(absence.getId(), absence.getStartDate(), absence.getEndDate(), absence.getReason());
    }

    @Transactional
    public void deleteAbsence(UUID userId, UUID absenceId) {
        UserAbsence absence = userAbsenceRepository.findById(absenceId)
                .orElseThrow(() -> new ResourceNotFoundException("Absence not found"));
        if (!absence.getUserId().equals(userId)) {
            throw new UnauthorizedException("Not your absence");
        }
        userAbsenceRepository.delete(absence);
    }

    private UserDto toUserDto(User user) {
        return new UserDto(
                user.getId(), user.getEmail(), user.getUsername(), user.getRole(), user.getLogoUrl(),
                user.getOpenrouterApiKey() != null && !user.getOpenrouterApiKey().isBlank(),
                user.getLlmModel(),
                user.getLlmBaseUrl()
        );
    }
}
