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

package dev.daymor.ultimanexus.jvm.application.contract.security;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link SystemActor} and {@link SystemActors}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SystemActorTest {

    /** The actor's name. */
    private static final String TAGGER = "tagger";

    /** The role. */
    private static final String ADMIN = "ADMIN";

    /** The principal name. */
    private static final String PRINCIPAL = "system:tagger";

    @Test
    void shouldPrefixThePrincipalNameWhenTheActorIsNamed() {

        final SystemActor actor = new SystemActor(TAGGER, Set.of(ADMIN));

        assertThat(actor.principalName()).isEqualTo(PRINCIPAL);
    }

    @Test
    void shouldRejectTheActorWhenItDeclaresNoRole() {

        final Set<String> none = Set.of();

        assertThatThrownBy(() -> new SystemActor(TAGGER, none)).isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("at least one role");
    }

    @Test
    void shouldRejectTheActorWhenTheNameCouldImpersonateTheSystemPrefix() {

        final Set<String> admin = Set.of(ADMIN);

        assertThatThrownBy(() -> new SystemActor(PRINCIPAL, admin)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new SystemActor("", admin)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldReturnTheDeclaredActorWhenItsNameIsRequired() {

        final SystemActor tagger = new SystemActor(TAGGER, Set.of(ADMIN));
        final SystemActors actors = SystemActors.of(List.of(tagger));

        assertThat(actors.require(TAGGER)).isEqualTo(tagger);
    }

    @Test
    void shouldRefuseTheNameWhenItWasNeverDeclared() {

        final SystemActors actors = SystemActors.of(List.of(new SystemActor(TAGGER, Set.of(ADMIN))));

        assertThatThrownBy(() -> actors.require("root")).isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("'root' is not declared");
    }

    @Test
    void shouldRejectTheRegistryWhenAnActorIsDeclaredTwice() {

        final List<SystemActor> twice
            = List.of(new SystemActor(TAGGER, Set.of(ADMIN)), new SystemActor(TAGGER, Set.of("USER")));

        assertThatThrownBy(() -> SystemActors.of(twice)).isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("declared twice");
    }
}
