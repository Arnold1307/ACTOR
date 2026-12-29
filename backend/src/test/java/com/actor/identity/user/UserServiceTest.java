package com.actor.identity.user;

import com.actor.shared.exception.ResourceNotFoundException;
import com.actor.shared.exception.UnauthorizedException;
import com.actor.shared.service.EncryptionService;
import com.actor.team.TeamRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock UserRepository userRepository;
    @Mock TeamRepository teamRepository;
    @Mock EncryptionService encryptionService;
    @Mock UserAbsenceRepository userAbsenceRepository;

    @InjectMocks UserService userService;

    UUID userId = UUID.randomUUID();

    // ── getMe / updateMe ─────────────────────────────────────────────────────

    @Test
    void getMe_unknownUser_throwsNotFound() {
        when(userRepository.findById(userId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userService.getMe(userId))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void getMe_reportsOnlyWhetherKeyExists_neverTheKey() {
        User user = user();
        user.setOpenrouterApiKey("encrypted-blob");
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));

        UserDto dto = userService.getMe(userId);

        assertThat(dto.hasLlmKey()).isTrue();
        assertThat(dto.toString()).doesNotContain("encrypted-blob");
        verifyNoInteractions(encryptionService);
    }

    @Test
    void updateMe_nullUsername_keepsExistingName() {
        User user = user();
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(userRepository.save(user)).thenReturn(user);

        UserDto dto = userService.updateMe(userId, new UpdateUserRequest(null));

        assertThat(dto.username()).isEqualTo("alice");
    }

    // ── updateLlmSettings ────────────────────────────────────────────────────

    @Test
    void updateLlmSettings_storesApiKeyEncrypted() {
        User user = user();
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(userRepository.save(user)).thenReturn(user);
        when(encryptionService.encrypt("sk-plain-secret")).thenReturn("enc(sk)");

        UserDto dto = userService.updateLlmSettings(userId,
                new UpdateLlmSettingsRequest("sk-plain-secret", "claude-sonnet", "https://llm.example"));

        assertThat(user.getOpenrouterApiKey()).isEqualTo("enc(sk)");
        assertThat(user.getLlmModel()).isEqualTo("claude-sonnet");
        assertThat(user.getLlmBaseUrl()).isEqualTo("https://llm.example");
        assertThat(dto.hasLlmKey()).isTrue();
    }

    @Test
    void updateLlmSettings_blankValuesClearSettings() {
        User user = user();
        user.setOpenrouterApiKey("enc(old)");
        user.setLlmModel("old-model");
        user.setLlmBaseUrl("https://old");
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(userRepository.save(user)).thenReturn(user);

        userService.updateLlmSettings(userId, new UpdateLlmSettingsRequest("  ", "", " "));

        assertThat(user.getOpenrouterApiKey()).isNull();
        assertThat(user.getLlmModel()).isNull();
        assertThat(user.getLlmBaseUrl()).isNull();
        verify(encryptionService, never()).encrypt(any());
    }

    @Test
    void updateLlmSettings_nullValuesLeaveSettingsUntouched() {
        User user = user();
        user.setOpenrouterApiKey("enc(old)");
        user.setLlmModel("old-model");
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(userRepository.save(user)).thenReturn(user);

        userService.updateLlmSettings(userId, new UpdateLlmSettingsRequest(null, null, null));

        assertThat(user.getOpenrouterApiKey()).isEqualTo("enc(old)");
        assertThat(user.getLlmModel()).isEqualTo("old-model");
    }

    @Test
    void setLlmSettingsForUser_storesApiKeyEncrypted() {
        User user = user();
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(encryptionService.encrypt("sk-admin-set")).thenReturn("enc(admin)");

        userService.setLlmSettingsForUser(userId,
                new SetLlmSettingsRequest("https://llm.example", "sk-admin-set", "model-x"));

        assertThat(user.getOpenrouterApiKey()).isEqualTo("enc(admin)");
        assertThat(user.getLlmModel()).isEqualTo("model-x");
        verify(userRepository).save(user);
    }

    // ── getLlmPreview / getLlmApiKey ─────────────────────────────────────────

    @Test
    void getLlmPreview_masksAllButLastFourCharacters() {
        User user = user();
        user.setOpenrouterApiKey("enc");
        user.setLlmModel("model-x");
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(encryptionService.decrypt("enc")).thenReturn("sk-abcdef1234");

        LlmPreviewDto preview = userService.getLlmPreview(userId);

        assertThat(preview.apiKeyMasked()).isEqualTo("●●●●●●●●●1234");
        assertThat(preview.apiKeyMasked()).doesNotContain("sk-abc");
        assertThat(preview.llmModel()).isEqualTo("model-x");
    }

    @Test
    void getLlmPreview_shortKeyIsFullyMasked() {
        User user = user();
        user.setOpenrouterApiKey("enc");
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(encryptionService.decrypt("enc")).thenReturn("abcd");

        assertThat(userService.getLlmPreview(userId).apiKeyMasked()).isEqualTo("●●●●");
    }

    @Test
    void getLlmPreview_nothingConfigured_returnsNull() {
        when(userRepository.findById(userId)).thenReturn(Optional.of(user()));

        assertThat(userService.getLlmPreview(userId)).isNull();
    }

    @Test
    void getLlmApiKey_decryptsStoredKey() {
        User user = user();
        user.setOpenrouterApiKey("enc");
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(encryptionService.decrypt("enc")).thenReturn("sk-plain");

        assertThat(userService.getLlmApiKey(userId)).isEqualTo("sk-plain");
    }

    @Test
    void getLlmApiKey_noKey_returnsNullWithoutDecrypting() {
        when(userRepository.findById(userId)).thenReturn(Optional.of(user()));

        assertThat(userService.getLlmApiKey(userId)).isNull();
        verifyNoInteractions(encryptionService);
    }

    // ── absences ─────────────────────────────────────────────────────────────

    @Test
    void createAbsence_savesForCallingUser() {
        LocalDate start = LocalDate.of(2026, 12, 20);
        LocalDate end = LocalDate.of(2026, 12, 31);
        when(userAbsenceRepository.save(any(UserAbsence.class))).thenAnswer(inv -> inv.getArgument(0));

        UserAbsenceDto dto = userService.createAbsence(userId, new CreateAbsenceRequest(start, end, "Urlaub"));

        verify(userAbsenceRepository).save(argThat(a -> a.getUserId().equals(userId)));
        assertThat(dto.startDate()).isEqualTo(start);
        assertThat(dto.endDate()).isEqualTo(end);
        assertThat(dto.reason()).isEqualTo("Urlaub");
    }

    @Test
    void createAbsence_endBeforeStart_isRejected() {
        CreateAbsenceRequest req = new CreateAbsenceRequest(
                LocalDate.of(2026, 12, 31), LocalDate.of(2026, 12, 20), "verdreht");

        assertThatThrownBy(() -> userService.createAbsence(userId, req))
                .isInstanceOf(IllegalArgumentException.class);
        verify(userAbsenceRepository, never()).save(any());
    }

    @Test
    void createAbsence_singleDay_isAllowed() {
        LocalDate day = LocalDate.of(2026, 12, 24);
        when(userAbsenceRepository.save(any(UserAbsence.class))).thenAnswer(inv -> inv.getArgument(0));

        assertThat(userService.createAbsence(userId, new CreateAbsenceRequest(day, day, null)).startDate())
                .isEqualTo(day);
    }

    @Test
    void deleteAbsence_ofAnotherUser_isRejected() {
        UUID absenceId = UUID.randomUUID();
        UserAbsence foreign = new UserAbsence();
        foreign.setId(absenceId);
        foreign.setUserId(UUID.randomUUID());
        when(userAbsenceRepository.findById(absenceId)).thenReturn(Optional.of(foreign));

        assertThatThrownBy(() -> userService.deleteAbsence(userId, absenceId))
                .isInstanceOf(UnauthorizedException.class);
        verify(userAbsenceRepository, never()).delete(any());
    }

    @Test
    void deleteAbsence_ownAbsence_isDeleted() {
        UUID absenceId = UUID.randomUUID();
        UserAbsence own = new UserAbsence();
        own.setId(absenceId);
        own.setUserId(userId);
        when(userAbsenceRepository.findById(absenceId)).thenReturn(Optional.of(own));

        userService.deleteAbsence(userId, absenceId);

        verify(userAbsenceRepository).delete(own);
    }

    @Test
    void deleteAbsence_unknownAbsence_throwsNotFound() {
        UUID absenceId = UUID.randomUUID();
        when(userAbsenceRepository.findById(absenceId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userService.deleteAbsence(userId, absenceId))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    private User user() {
        User user = new User();
        user.setId(userId);
        user.setEmail("alice@actor.dev");
        user.setUsername("alice");
        user.setRole(UserRole.USER);
        return user;
    }
}
