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

package dev.daymor.ultimanexus.jvm.configuration.spring.ratelimit;

import org.junit.jupiter.api.Test;
import org.springframework.aot.hint.MemberCategory;
import org.springframework.aot.hint.RuntimeHints;
import org.springframework.aot.hint.predicate.ReflectionHintsPredicates;
import org.springframework.aot.hint.predicate.RuntimeHintsPredicates;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.RateLimited;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies the {@link RateLimitRuntimeHintsRegistrar} registers
 * reflection metadata for the runtime-retained {@link RateLimited}
 * marker the framework's {@code RateLimitInterceptor} reads when
 * reconstructing the rate-limit policy at request time.
 *
 * <p>
 * Regression here would surface only at native-image runtime: the
 * interceptor's {@code handler.getAnnotation(RateLimited.class)}
 * followed by its attribute reads would fail once the declared
 * methods were no longer reachable, silently disabling rate limiting
 * while the JVM build stayed green.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class RateLimitRuntimeHintsRegistrarTest {

    /** Fresh hints container exercised per test. */
    private final RuntimeHints hints = new RuntimeHints();

    /** Registrar under test. */
    private final RateLimitRuntimeHintsRegistrar registrar = new RateLimitRuntimeHintsRegistrar();

    @Test
    void shouldRegisterRateLimitedAnnotationWithDeclaredMethodsWhenInvoked() {

        registrar.registerHints(hints, null);

        final ReflectionHintsPredicates predicates = RuntimeHintsPredicates.reflection();
        assertThat(predicates.onType(RateLimited.class).withMemberCategory(MemberCategory.INVOKE_DECLARED_METHODS))
            .accepts(hints);
    }
}
