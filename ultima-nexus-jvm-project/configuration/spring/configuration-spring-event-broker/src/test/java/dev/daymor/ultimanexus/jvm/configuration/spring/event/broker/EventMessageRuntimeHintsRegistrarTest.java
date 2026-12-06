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

package dev.daymor.ultimanexus.jvm.configuration.spring.event.broker;

import org.junit.jupiter.api.Test;
import org.springframework.aot.hint.RuntimeHints;
import org.springframework.aot.hint.predicate.ReflectionHintsPredicates;
import org.springframework.aot.hint.predicate.RuntimeHintsPredicates;

import dev.daymor.ultimanexus.jvm.application.contract.event.EventMessage;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventType;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies the {@link EventMessageRuntimeHintsRegistrar} registers
 * binding reflection metadata for the {@link EventMessage} envelope so
 * broker serialization succeeds in a native image.
 *
 * <p>
 * Regression here would surface only at native-image runtime: Spring
 * Cloud Stream's message conversion would fail to reflect over the
 * record's components or canonical constructor while the JVM build
 * stayed green. The second test pins the self-maintaining contract: the
 * binding walk registers the transitively-reachable {@link EventType}
 * component without it being enumerated by the registrar, so a future
 * component is covered automatically.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class EventMessageRuntimeHintsRegistrarTest {

    /** Fresh hints container exercised per test. */
    private final RuntimeHints hints = new RuntimeHints();

    /** Registrar under test. */
    private final EventMessageRuntimeHintsRegistrar registrar = new EventMessageRuntimeHintsRegistrar();

    @Test
    void shouldRegisterEventMessageReflectionWhenInvoked() {

        registrar.registerHints(hints, null);

        final ReflectionHintsPredicates predicates = RuntimeHintsPredicates.reflection();
        assertThat(predicates.onType(EventMessage.class)).as("envelope reflection registered").accepts(hints);
    }

    @Test
    void shouldRegisterTransitiveComponentReflectionWhenInvoked() {

        registrar.registerHints(hints, null);

        final ReflectionHintsPredicates predicates = RuntimeHintsPredicates.reflection();
        assertThat(predicates.onType(EventType.class)).as("transitive component reflection registered").accepts(hints);
    }
}
