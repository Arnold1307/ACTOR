package com.actor.shared.security;

import com.actor.identity.user.UserRole;
import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TeamSecurityTest {

    private static final UUID TEAM_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID USER_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");

    @Mock
    private JwtService jwtService;
    @Mock
    private JdbcTemplate jdbcTemplate;
    @Mock
    private Authentication authentication;
    @Mock
    private Claims claims;

    @InjectMocks
    private TeamSecurity teamSecurity;

    private void givenMemberWithJwtRole(UserRole role) {
        when(authentication.getDetails()).thenReturn(claims);
        when(jwtService.getRole(claims)).thenReturn(role);
        when(jwtService.getTeamIds(claims)).thenReturn(List.of(TEAM_ID));
    }

    @Test
    void teamAdminMembershipRow_grantsTeamAdminRights() {
        givenMemberWithJwtRole(UserRole.USER);
        when(authentication.getPrincipal()).thenReturn(USER_ID);
        when(jdbcTemplate.queryForObject(anyString(), eq(Integer.class), eq(TEAM_ID), eq(USER_ID)))
                .thenReturn(1);

        assertThat(teamSecurity.isTeamAdmin(TEAM_ID, authentication)).isTrue();

        // Der Zaehler muss TEAM_ADMIN-Memberships beruecksichtigen — TeamService.create()
        // und AuthService.register() schreiben team_role='TEAM_ADMIN' fuer den Gruender.
        ArgumentCaptor<String> sql = ArgumentCaptor.forClass(String.class);
        verify(jdbcTemplate).queryForObject(sql.capture(), eq(Integer.class), eq(TEAM_ID), eq(USER_ID));
        assertThat(sql.getValue()).contains("TEAM_ADMIN");
    }

    @Test
    void productOwnerMembershipRow_grantsTeamAdminRights() {
        givenMemberWithJwtRole(UserRole.USER);
        when(authentication.getPrincipal()).thenReturn(USER_ID);
        when(jdbcTemplate.queryForObject(anyString(), eq(Integer.class), eq(TEAM_ID), eq(USER_ID)))
                .thenReturn(1);

        assertThat(teamSecurity.isTeamAdmin(TEAM_ID, authentication)).isTrue();

        ArgumentCaptor<String> sql = ArgumentCaptor.forClass(String.class);
        verify(jdbcTemplate).queryForObject(sql.capture(), eq(Integer.class), eq(TEAM_ID), eq(USER_ID));
        assertThat(sql.getValue()).contains("PRODUCT_OWNER");
    }

    @Test
    void plainMemberWithoutAdminRole_isNotTeamAdmin() {
        givenMemberWithJwtRole(UserRole.USER);
        when(authentication.getPrincipal()).thenReturn(USER_ID);
        when(jdbcTemplate.queryForObject(anyString(), eq(Integer.class), eq(TEAM_ID), eq(USER_ID)))
                .thenReturn(0);

        assertThat(teamSecurity.isTeamAdmin(TEAM_ID, authentication)).isFalse();
    }

    @Test
    void jwtRoleTeamAdmin_grantsWithoutDatabaseLookup() {
        givenMemberWithJwtRole(UserRole.TEAM_ADMIN);

        assertThat(teamSecurity.isTeamAdmin(TEAM_ID, authentication)).isTrue();
        verifyNoInteractions(jdbcTemplate);
    }

    @Test
    void jwtRoleAdmin_grantsWithoutDatabaseLookup() {
        // ADMIN ist schon in isMember() wahr — getTeamIds wird nie gelesen.
        when(authentication.getDetails()).thenReturn(claims);
        when(jwtService.getRole(claims)).thenReturn(UserRole.ADMIN);

        assertThat(teamSecurity.isTeamAdmin(TEAM_ID, authentication)).isTrue();
        verifyNoInteractions(jdbcTemplate);
    }
}
