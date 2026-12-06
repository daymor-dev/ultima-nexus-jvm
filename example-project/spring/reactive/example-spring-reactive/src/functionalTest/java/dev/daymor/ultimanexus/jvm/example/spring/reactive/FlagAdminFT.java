/*
 * Copyright (C) 2025 daymor.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package dev.daymor.ultimanexus.jvm.example.spring.reactive;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.JwtTestFactory;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End-to-end proof that the reactive flag admin routes are mounted when a store type is configured and
 * {@code admin.enabled} is on (finding 107), and that any signed-in caller may read the flags while only an
 * administrator may switch them (finding 106).
 *
 * <p>
 * The application is the real one: the R2DBC store is built by the auto-configuration, so the test fails when the
 * controller's condition is evaluated before the store bean exists and the routes answer {@code 404}, and when the
 * reloader's first reload runs before Flyway has created the table.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(OutputCaptureExtension.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({
    PostgresContainerTestConfig.class, SecuredFtTestConfig.class
})
class FlagAdminFT {

    /** The flag collection. */
    private static final String FLAGS = "/api/flags";

    /** The role of an ordinary signed-in caller. */
    private static final String USER = "USER";

    /** The role that may switch flags. */
    private static final String ADMIN = "ADMIN";

    /** The body switching a flag off. */
    private static final String OFF = "{\"enabled\":false}";

    /** The flag the application configures. */
    private static final String FLAG = "beta-banner";

    /** Selects the configured flag in a listing. */
    private static final String SELECT = "$[?(@.name == '" + FLAG + "')]";

    /** Selects the configured flag's state in a listing. */
    private static final String ENABLED = SELECT + ".enabled";

    /** The randomly assigned reactive server port. */
    @LocalServerPort
    private int port;

    /** Mints the bearer token every request needs. */
    @Autowired
    private JwtTestFactory jwtTestFactory;

    @Test
    void shouldHaveLoadedTheOverridesAtStartupWithoutFailure(final CapturedOutput output) {

        assertThat(output.getAll()).doesNotContain("Could not reload the feature flag overrides")
            .doesNotContain("relation \"feature_flag_override\"");
    }

    @Test
    void shouldAnswerUnauthorizedWhenNobodyIsSignedIn() {

        WebTestClient.bindToServer()
            .baseUrl("http://localhost:" + port)
            .build()
            .get()
            .uri(FLAGS)
            .exchange()
            .expectStatus()
            .isUnauthorized();
    }

    @Test
    void shouldListTheFlagsToSignedInCallerWithoutTheAdminRole() {

        as(USER).get().uri(FLAGS).exchange().expectStatus().isOk().expectBody().jsonPath(ENABLED).isEqualTo(true);
    }

    @Test
    void shouldAnswerForbiddenWhenCallerWithoutTheAdminRoleSwitchesFlag() {

        switchOff(USER, FLAG).expectStatus().isForbidden();
        as(USER).delete().uri(FLAGS + "/" + FLAG).exchange().expectStatus().isForbidden();
    }

    @Test
    void shouldAnswerNotFoundWhenAdministratorSwitchesUnknownFlag() {

        switchOff(ADMIN, "no-such-flag").expectStatus().isNotFound();
    }

    @Test
    void shouldReturnTheChangeWhenAdministratorSwitchesFlag() {

        try {

            switchOff(ADMIN, FLAG).expectStatus().isOk();

            as(USER).get()
                .uri(FLAGS)
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath(ENABLED)
                .isEqualTo(false)
                .jsonPath(SELECT + ".overridden")
                .isEqualTo(true);
        } finally {

            as(ADMIN).delete().uri(FLAGS + "/" + FLAG).exchange().expectStatus().isOk();
        }
    }

    private WebTestClient.ResponseSpec switchOff(final String role, final String flag) {

        return as(role).put().uri(FLAGS + "/" + flag).contentType(MediaType.APPLICATION_JSON).bodyValue(OFF).exchange();
    }

    private WebTestClient as(final String role) {

        return AuthenticatedWebTestClients.boundTo(port, jwtTestFactory, role);
    }
}
