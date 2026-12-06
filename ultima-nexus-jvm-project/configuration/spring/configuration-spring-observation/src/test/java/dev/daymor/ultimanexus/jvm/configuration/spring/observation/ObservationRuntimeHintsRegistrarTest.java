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

package dev.daymor.ultimanexus.jvm.configuration.spring.observation;

import io.micrometer.observation.annotation.Observed;
import org.junit.jupiter.api.Test;
import org.springframework.aot.hint.MemberCategory;
import org.springframework.aot.hint.RuntimeHints;
import org.springframework.aot.hint.predicate.ReflectionHintsPredicates;
import org.springframework.aot.hint.predicate.RuntimeHintsPredicates;

import dev.daymor.ultimanexus.jvm.annotation.Logged;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies the {@link ObservationRuntimeHintsRegistrar} registers
 * reflection metadata for the runtime-retained annotations the
 * framework's observation convention reads at request time: the
 * framework's {@link Logged} and Micrometer's {@link Observed}.
 *
 * <p>
 * Regression here would surface only at native-image runtime: the
 * convention's {@code Logged.class.getMethod(attribute).invoke(...)}
 * lookup and its {@code getAnnotation(Observed.class)} read followed by
 * {@code observed.name()} would fail once the declared methods were no
 * longer reachable, silently disabling per-entity {@code @Logged}
 * overrides and the {@code @Observed} span-name prefix while the JVM
 * build stayed green.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ObservationRuntimeHintsRegistrarTest {

    /** Fresh hints container exercised per test. */
    private final RuntimeHints hints = new RuntimeHints();

    /** Registrar under test. */
    private final ObservationRuntimeHintsRegistrar registrar = new ObservationRuntimeHintsRegistrar();

    @Test
    void shouldRegisterLoggedAnnotationWithDeclaredMethodsWhenInvoked() {

        // Arrange / Act
        registrar.registerHints(hints, null);

        // Assert
        final ReflectionHintsPredicates predicates = RuntimeHintsPredicates.reflection();
        assertThat(predicates.onType(Logged.class).withMemberCategory(MemberCategory.INVOKE_DECLARED_METHODS))
            .accepts(hints);
    }

    @Test
    void shouldRegisterMicrometerObservedAnnotationWithDeclaredMethodsWhenInvoked() {

        // Arrange / Act
        registrar.registerHints(hints, null);

        // Assert
        final ReflectionHintsPredicates predicates = RuntimeHintsPredicates.reflection();
        assertThat(predicates.onType(Observed.class).withMemberCategory(MemberCategory.INVOKE_DECLARED_METHODS))
            .accepts(hints);
    }
}
