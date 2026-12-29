package com.actor.team;

import com.actor.AbstractIntegrationTest;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@SuppressWarnings("unchecked")
@Tag("docker")
class TeamIntegrationTest extends AbstractIntegrationTest {

    @Test
    void createTeam_succeeds() {
        // Arrange
        Map<String, Object> auth = register("teamcreate@example.com", "teamcreator", "password123");
        String token = (String) auth.get("token");

        // Act
        Map<String, Object> req = Map.of("name", "My New Team");
        ResponseEntity<Map> response = restTemplate.exchange(
                baseUrl() + "/teams",
                HttpMethod.POST,
                new org.springframework.http.HttpEntity<>(req, authHeaders(token)),
                Map.class
        );

        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map<String, Object> created = response.getBody();
        assertThat(created).isNotNull();
        assertThat(created.get("name")).isEqualTo("My New Team");
        assertThat(created.get("id")).isNotNull();
    }

    @Test
    void getTeamMembers_returnsMember() {
        // Arrange
        Map<String, Object> auth = register("membertest@example.com", "memberuser", "password123");
        String token = (String) auth.get("token");

        List<Map<String, Object>> teams =
                (List<Map<String, Object>>) get("/users/me/teams", token, List.class);
        assertThat(teams).isNotEmpty();
        String teamId = (String) teams.get(0).get("id");

        // Act
        List<Map<String, Object>> members =
                (List<Map<String, Object>>) get("/teams/" + teamId + "/members", token, List.class);

        // Assert
        assertThat(members).isNotEmpty();
        assertThat(members.stream().anyMatch(m -> "memberuser".equals(m.get("username")))).isTrue();
    }

    @Test
    void addMember_thenRemoveMember_changesMemberCount() {
        // Arrange — register two users
        Map<String, Object> auth1 = register("owner@example.com", "teamowner", "password123");
        String token1 = (String) auth1.get("token");

        Map<String, Object> auth2 = register("invited@example.com", "inviteduser", "password123");
        Map<String, Object> user2 = (Map<String, Object>) auth2.get("user");
        String user2Id = (String) user2.get("id");

        List<Map<String, Object>> teams1 =
                (List<Map<String, Object>>) get("/users/me/teams", token1, List.class);
        assertThat(teams1).isNotEmpty();
        String teamId = (String) teams1.get(0).get("id");

        // Record member count before adding
        List<Map<String, Object>> membersBefore =
                (List<Map<String, Object>>) get("/teams/" + teamId + "/members", token1, List.class);
        int countBefore = membersBefore.size();

        // Act — add second user
        Map<String, Object> addReq = Map.of("userId", user2Id);
        ResponseEntity<Void> addResponse = restTemplate.exchange(
                baseUrl() + "/teams/" + teamId + "/members",
                HttpMethod.POST,
                new org.springframework.http.HttpEntity<>(addReq, authHeaders(token1)),
                Void.class
        );
        assertThat(addResponse.getStatusCode()).isEqualTo(HttpStatus.OK);

        List<Map<String, Object>> membersAfterAdd =
                (List<Map<String, Object>>) get("/teams/" + teamId + "/members", token1, List.class);
        assertThat(membersAfterAdd.size()).isEqualTo(countBefore + 1);

        // Act — remove second user
        ResponseEntity<Void> removeResponse = restTemplate.exchange(
                baseUrl() + "/teams/" + teamId + "/members/" + user2Id,
                HttpMethod.DELETE,
                new org.springframework.http.HttpEntity<>(authHeaders(token1)),
                Void.class
        );
        assertThat(removeResponse.getStatusCode()).isEqualTo(HttpStatus.OK);

        List<Map<String, Object>> membersAfterRemove =
                (List<Map<String, Object>>) get("/teams/" + teamId + "/members", token1, List.class);
        assertThat(membersAfterRemove.size()).isEqualTo(countBefore);
    }
}
