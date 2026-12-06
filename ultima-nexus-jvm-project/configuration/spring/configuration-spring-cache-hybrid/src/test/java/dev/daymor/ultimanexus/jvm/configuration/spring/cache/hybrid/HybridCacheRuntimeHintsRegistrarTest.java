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

package dev.daymor.ultimanexus.jvm.configuration.spring.cache.hybrid;

import org.junit.jupiter.api.Test;
import org.springframework.aot.hint.MemberCategory;
import org.springframework.aot.hint.RuntimeHints;
import org.springframework.aot.hint.predicate.ReflectionHintsPredicates;
import org.springframework.aot.hint.predicate.RuntimeHintsPredicates;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.cache.hybrid.HybridCache;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.cache.hybrid.InvalidationMessage;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.cache.hybrid.NearCacheInvalidationListener;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.cache.hybrid.NearCacheInvalidationPublisher;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.cache.hybrid.TwoTierCacheManager;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies the {@link HybridCacheRuntimeHintsRegistrar} registers the
 * full two-tier pub/sub stack types so native-image builds can
 * construct the manager, decode wire-format
 * {@code InvalidationMessage}s, and dispatch them through the
 * publisher / listener pair.
 *
 * <p>
 * Regression here would let a GraalVM build start successfully but
 * silently lose cross-replica near-cache invalidations the first time
 * a write event fires, producing stale reads with no exception.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class HybridCacheRuntimeHintsRegistrarTest {

    /** Fresh hints container exercised per test. */
    private final RuntimeHints hints = new RuntimeHints();

    /** Registrar under test. */
    private final HybridCacheRuntimeHintsRegistrar registrar = new HybridCacheRuntimeHintsRegistrar();

    @Test
    void shouldRegisterTwoTierStackWithConstructorsAndPublicMethodsWhenInvoked() {

        // Arrange / Act
        registrar.registerHints(hints, null);

        // Assert
        final ReflectionHintsPredicates predicates = RuntimeHintsPredicates.reflection();
        assertThat(predicates.onType(TwoTierCacheManager.class)
            .withMemberCategories(MemberCategory.INVOKE_PUBLIC_METHODS, MemberCategory.INVOKE_DECLARED_CONSTRUCTORS))
            .accepts(hints);
        assertThat(predicates.onType(HybridCache.class)
            .withMemberCategories(MemberCategory.INVOKE_PUBLIC_METHODS, MemberCategory.INVOKE_DECLARED_CONSTRUCTORS))
            .accepts(hints);
        assertThat(predicates.onType(InvalidationMessage.class)
            .withMemberCategories(MemberCategory.INVOKE_PUBLIC_METHODS, MemberCategory.INVOKE_DECLARED_CONSTRUCTORS))
            .accepts(hints);
        assertThat(predicates.onType(NearCacheInvalidationPublisher.class)
            .withMemberCategories(MemberCategory.INVOKE_PUBLIC_METHODS, MemberCategory.INVOKE_DECLARED_CONSTRUCTORS))
            .accepts(hints);
        assertThat(predicates.onType(NearCacheInvalidationListener.class)
            .withMemberCategories(MemberCategory.INVOKE_PUBLIC_METHODS, MemberCategory.INVOKE_DECLARED_CONSTRUCTORS))
            .accepts(hints);
        assertThat(predicates.onType(RedisMessageListenerContainer.class)
            .withMemberCategories(MemberCategory.INVOKE_PUBLIC_METHODS, MemberCategory.INVOKE_DECLARED_CONSTRUCTORS))
            .accepts(hints);
    }
}
