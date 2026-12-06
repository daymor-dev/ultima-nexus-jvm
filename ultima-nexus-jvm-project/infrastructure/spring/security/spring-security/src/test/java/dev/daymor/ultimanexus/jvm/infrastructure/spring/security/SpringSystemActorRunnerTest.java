/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.security;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import dev.daymor.ultimanexus.jvm.application.contract.security.Principal;
import dev.daymor.ultimanexus.jvm.application.contract.security.SystemActor;
import dev.daymor.ultimanexus.jvm.application.contract.security.SystemActors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link SpringSystemActorRunner}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SpringSystemActorRunnerTest {

    /** The actor's name. */
    private static final String TAGGER = "tagger";

    /** A role. */
    private static final String ADMIN = "ADMIN";

    /** A role. */
    private static final String USER = "USER";

    /** The principal name. */
    private static final String PRINCIPAL = "system:tagger";

    /** The failure message. */
    private static final String BOOM = "boom";

    /** The runner under test. */
    private final SpringSystemActorRunner runner
        = new SpringSystemActorRunner(SystemActors.of(List.of(new SystemActor(TAGGER, Set.of(ADMIN, USER)))));

    /** Reads the acting principal. */
    private final SpringSecurityContextAccessor accessor = new SpringSecurityContextAccessor();

    @AfterEach
    void clearContext() {

        SecurityContextHolder.clearContext();
    }

    @Test
    void shouldExposeTheActorAsThePrincipalWhenWorkRunsAsIt() {

        final Principal acting = runner.call(TAGGER, () -> accessor.currentPrincipal().orElseThrow());

        assertThat(acting.name()).isEqualTo(PRINCIPAL);
        assertThat(acting.roles()).containsExactlyInAnyOrder(ADMIN, USER);
        assertThat(acting.claims()).containsEntry(SystemActor.CLAIM, Boolean.TRUE);
    }

    @Test
    void shouldRestoreAnEmptyContextWhenTheWorkEnds() {

        runner.run(TAGGER, () -> assertThat(accessor.currentPrincipal()).isPresent());

        assertThat(accessor.currentPrincipal()).isEmpty();
        assertThat(MDC.get(SpringSystemActorRunner.MDC_KEY)).isNull();
    }

    @Test
    void shouldRestoreTheContextWhenTheWorkThrows() {

        assertThatThrownBy(() -> runner.run(TAGGER, () -> {

            throw new IllegalStateException(BOOM);
        })).hasMessage(BOOM);

        assertThat(accessor.currentPrincipal()).isEmpty();
    }

    @Test
    void shouldSetTheMdcEntryWhenWorkRunsAsTheActor() {

        final String seen = runner.call(TAGGER, () -> MDC.get(SpringSystemActorRunner.MDC_KEY));

        assertThat(seen).isEqualTo(PRINCIPAL);
    }

    @Test
    void shouldRefuseAnUndeclaredActor() {

        assertThatThrownBy(() -> runner.run("root", () -> {})).isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("'root' is not declared");
    }

    @Test
    void shouldRefuseWhenSomeoneIsSignedInOnTheThread() {

        final TestingAuthenticationToken person = new TestingAuthenticationToken("alice", "pw", "ROLE_USER");
        person.setAuthenticated(true);
        SecurityContextHolder.getContext().setAuthentication(person);

        assertThatThrownBy(() -> runner.run(TAGGER, () -> {})).isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("'alice' is signed in");
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isSameAs(person);
    }
}
