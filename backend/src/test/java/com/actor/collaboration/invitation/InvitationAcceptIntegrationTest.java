package com.actor.collaboration.invitation;

import com.actor.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** Ein Einladungslink allein darf nicht in ein bestehendes Konto führen. */
class InvitationAcceptIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void bestehendesKontoBrauchtSeinPasswort() {
        String email = "gast-" + UUID.randomUUID() + "@example.com";
        register(email, "gast", "richtiges-passwort");
        UUID token = invite(email);

        assertThat(get("/invitations/" + token, null, Map.class).get("accountExists")).isEqualTo(true);

        ResponseEntity<Map> falsch = accept(token, "falsches-passwort");
        assertThat(falsch.getStatusCode().value()).isEqualTo(401);
        assertThat(falsch.getBody()).doesNotContainKey("token");
        assertThat(teamCount(email)).isEqualTo(1);

        // Der Fehlversuch verbraucht die Einladung nicht.
        ResponseEntity<Map> richtig = accept(token, "richtiges-passwort");
        assertThat(richtig.getStatusCode().value()).isEqualTo(200);
        assertThat(richtig.getBody().get("token")).isNotNull();
        assertThat(teamCount(email)).isEqualTo(2);
    }

    @Test
    void neuesKontoWirdMitDemGewaehltenPasswortAngelegt() {
        String email = "neu-" + UUID.randomUUID() + "@example.com";
        UUID token = invite(email);

        assertThat(get("/invitations/" + token, null, Map.class).get("accountExists")).isEqualTo(false);
        assertThat(accept(token, "neues-passwort").getStatusCode().value()).isEqualTo(200);
        assertThat(login(email, "neues-passwort").get("token")).isNotNull();
    }

    private ResponseEntity<Map> accept(UUID token, String password) {
        return post("/invitations/" + token + "/accept", Map.of("password", password), null, Map.class);
    }

    private UUID invite(String email) {
        String owner = (String) register("chef-" + UUID.randomUUID() + "@example.com", "chef", "password123").get("token");
        List<Map<String, Object>> teams = (List<Map<String, Object>>) get("/users/me/teams", owner, List.class);
        ResponseEntity<Map> created = post("/teams/" + teams.get(0).get("id") + "/invitations",
                Map.of("email", email, "name", "Gast", "teamRole", "DEVELOPER"), owner, Map.class);
        assertThat(created.getStatusCode().value()).isEqualTo(200);
        return jdbcTemplate.queryForObject("SELECT token FROM team_invitations WHERE email = ?", UUID.class, email);
    }

    private int teamCount(String email) {
        return jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM user_team_membership m JOIN users u ON u.id = m.user_id WHERE u.email = ?",
                Integer.class, email);
    }
}
