package com.actor.integration.vcs;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PushBranchTest {

    private static final String REPO = "https://github.com/acme/app";

    private final VcsClient client = mock();
    private final VcsConnection connection = mock();

    @BeforeEach
    void setUp() {
        when(connection.getRepoUrl()).thenReturn(REPO);
        when(connection.getDefaultBranch()).thenReturn("develop");
        when(client.getDefaultBranch(REPO)).thenReturn("trunk");
    }

    @ParameterizedTest
    @ValueSource(strings = {"actor/task-1234abcd", "feature/mein-feature", "release-1.2", "main-fix", "fix/main", " feature/x "})
    void acceptsOwnBranches(String name) {
        assertThat(PushBranch.require(name, client, connection)).isEqualTo(name.strip());
    }

    @ParameterizedTest
    @ValueSource(strings = {"main", "MAIN", " main ", "master", "develop", "trunk"})
    void refusesDefaultBranches(String name) {
        assertThatThrownBy(() -> PushBranch.require(name, client, connection))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Standard-Branch");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "refs/heads/main", "heads/main", "x/../main", "x/./main", "..", "main?x", "main#x", "m%61in",
            "x\\..\\main", "/main", "main/", "x//main", "-f", "a b", "main\nx", "main.", "a.lock", "a..b", "a@{1}", "a:main"})
    void refusesNamesThatCouldPointElsewhere(String name) {
        assertThatThrownBy(() -> PushBranch.require(name, client, connection))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Ungültiger Branch-Name");
    }

    @Test
    void doesNotGuessWhenTheProviderCannotNameTheDefaultBranch() {
        when(client.getDefaultBranch(REPO)).thenThrow(new IllegalStateException("HTTP 403"));
        assertThatThrownBy(() -> PushBranch.require("feature/x", client, connection))
                .isInstanceOf(IllegalStateException.class);
    }
}
