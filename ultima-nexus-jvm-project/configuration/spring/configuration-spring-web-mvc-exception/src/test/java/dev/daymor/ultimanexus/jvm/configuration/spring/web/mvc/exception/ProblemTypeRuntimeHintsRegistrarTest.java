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

package dev.daymor.ultimanexus.jvm.configuration.spring.web.mvc.exception;

import org.junit.jupiter.api.Test;
import org.springframework.aot.hint.MemberCategory;
import org.springframework.aot.hint.RuntimeHints;
import org.springframework.aot.hint.predicate.ReflectionHintsPredicates;
import org.springframework.aot.hint.predicate.RuntimeHintsPredicates;

import dev.daymor.ultimanexus.jvm.annotation.ProblemType;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies the {@link ProblemTypeRuntimeHintsRegistrar} registers
 * reflection metadata for the runtime-retained {@link ProblemType}
 * annotation the framework's {@code ProblemTypeResolver} reads when
 * building an RFC 9457 {@code type} URI.
 *
 * <p>
 * Regression here would surface only at native-image runtime: the
 * resolver's {@code carrier.getAnnotation(ProblemType.class)} followed
 * by {@code annotation.value()} would fail once the declared methods
 * were no longer reachable, silently dropping the {@code type} member
 * from error responses while the JVM build stayed green.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ProblemTypeRuntimeHintsRegistrarTest {

    /** Fresh hints container exercised per test. */
    private final RuntimeHints hints = new RuntimeHints();

    /** Registrar under test. */
    private final ProblemTypeRuntimeHintsRegistrar registrar = new ProblemTypeRuntimeHintsRegistrar();

    @Test
    void shouldRegisterProblemTypeAnnotationWithDeclaredMethodsWhenInvoked() {

        // Arrange / Act
        registrar.registerHints(hints, null);

        // Assert
        final ReflectionHintsPredicates predicates = RuntimeHintsPredicates.reflection();
        assertThat(predicates.onType(ProblemType.class).withMemberCategory(MemberCategory.INVOKE_DECLARED_METHODS))
            .accepts(hints);
    }
}
