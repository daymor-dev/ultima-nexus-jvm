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

package dev.daymor.ultimanexus.jvm.configuration.spring.mvc.idempotency;

import org.junit.jupiter.api.Test;
import org.springframework.aot.hint.MemberCategory;
import org.springframework.aot.hint.RuntimeHints;
import org.springframework.aot.hint.predicate.ReflectionHintsPredicates;
import org.springframework.aot.hint.predicate.RuntimeHintsPredicates;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.idempotency.Idempotent;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies the {@link IdempotencyRuntimeHintsRegistrar} declares the
 * {@link Idempotent} marker reachable for reflective method lookup at
 * native-image runtime.
 *
 * <p>
 * Regression here would silently break
 * {@code IdempotencyKeyFilter}'s {@code Method#isAnnotationPresent}
 * probe in a GraalVM build: every annotated controller method would
 * be treated as non-idempotent and replay protection would vanish
 * with no warning.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class IdempotencyRuntimeHintsRegistrarTest {

    /** Fresh hints container exercised per test. */
    private final RuntimeHints hints = new RuntimeHints();

    /** Registrar under test. */
    private final IdempotencyRuntimeHintsRegistrar registrar = new IdempotencyRuntimeHintsRegistrar();

    @Test
    void shouldRegisterIdempotentAnnotationWithDeclaredMethodsWhenInvoked() {

        // Arrange / Act
        registrar.registerHints(hints, null);

        // Assert
        final ReflectionHintsPredicates predicates = RuntimeHintsPredicates.reflection();
        assertThat(predicates.onType(Idempotent.class).withMemberCategory(MemberCategory.INVOKE_DECLARED_METHODS))
            .accepts(hints);
    }
}
