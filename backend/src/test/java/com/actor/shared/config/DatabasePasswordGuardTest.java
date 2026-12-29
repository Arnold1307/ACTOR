package com.actor.shared.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DatabasePasswordGuardTest {

    @Test
    void devProfileAllowsDefaultPassword() {
        MockEnvironment env = new MockEnvironment().withProperty("dummy", "1");
        env.setActiveProfiles("dev");

        assertThatCode(() -> new DatabasePasswordGuard(env, "changeme").verify())
                .doesNotThrowAnyException();
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   ", "changeme", "CHANGEME"})
    void prodProfileRejectsEmptyOrDefaultPassword(String password) {
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles("prod");

        assertThatThrownBy(() -> new DatabasePasswordGuard(env, password).verify())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("changeme");
    }

    @Test
    void productionProfileRejectsDefaultPasswordAndAcceptsStrongPassword() {
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles("production");

        assertThatThrownBy(() -> new DatabasePasswordGuard(env, "changeme").verify())
                .isInstanceOf(IllegalStateException.class);
        assertThatCode(() -> new DatabasePasswordGuard(env, "sicheres-prod-passwort-2026").verify())
                .doesNotThrowAnyException();
    }
}
