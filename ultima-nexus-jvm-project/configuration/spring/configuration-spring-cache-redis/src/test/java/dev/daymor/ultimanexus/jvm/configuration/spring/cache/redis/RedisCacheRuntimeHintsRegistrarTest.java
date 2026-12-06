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

package dev.daymor.ultimanexus.jvm.configuration.spring.cache.redis;

import org.junit.jupiter.api.Test;
import org.springframework.aot.hint.MemberCategory;
import org.springframework.aot.hint.RuntimeHints;
import org.springframework.aot.hint.predicate.ReflectionHintsPredicates;
import org.springframework.aot.hint.predicate.RuntimeHintsPredicates;
import org.springframework.data.redis.cache.RedisCache;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.serializer.JdkSerializationRedisSerializer;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.cache.redis.RedisCacheCustomizer;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.cache.redis.RedisRegionSpec;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies the {@link RedisCacheRuntimeHintsRegistrar} registers the
 * framework-owned Redis cache types Spring Boot's own auto-configured
 * Redis hints do not cover.
 *
 * <p>
 * Regression here would surface only at native-image runtime as
 * {@code ClassNotFoundException} or {@code NoSuchMethodException}
 * when the AOT-generated configuration tries to build the cache
 * manager or apply a region spec — the JVM build stays green.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class RedisCacheRuntimeHintsRegistrarTest {

    /** Fresh hints container exercised per test. */
    private final RuntimeHints hints = new RuntimeHints();

    /** Registrar under test. */
    private final RedisCacheRuntimeHintsRegistrar registrar = new RedisCacheRuntimeHintsRegistrar();

    @Test
    void shouldRegisterRedisCacheStackWithConstructorsAndPublicMethodsWhenInvoked() {

        // Arrange / Act
        registrar.registerHints(hints, null);

        // Assert
        final ReflectionHintsPredicates predicates = RuntimeHintsPredicates.reflection();
        assertThat(predicates.onType(RedisCacheManager.class)
            .withMemberCategories(MemberCategory.INVOKE_PUBLIC_METHODS, MemberCategory.INVOKE_DECLARED_CONSTRUCTORS))
            .accepts(hints);
        assertThat(predicates.onType(RedisCacheConfiguration.class)
            .withMemberCategories(MemberCategory.INVOKE_PUBLIC_METHODS, MemberCategory.INVOKE_DECLARED_CONSTRUCTORS))
            .accepts(hints);
        assertThat(predicates.onType(RedisCache.class)
            .withMemberCategories(MemberCategory.INVOKE_PUBLIC_METHODS, MemberCategory.INVOKE_DECLARED_CONSTRUCTORS))
            .accepts(hints);
        assertThat(predicates.onType(JdkSerializationRedisSerializer.class)
            .withMemberCategories(MemberCategory.INVOKE_PUBLIC_METHODS, MemberCategory.INVOKE_DECLARED_CONSTRUCTORS))
            .accepts(hints);
        assertThat(predicates.onType(RedisCacheCustomizer.class)
            .withMemberCategories(MemberCategory.INVOKE_PUBLIC_METHODS, MemberCategory.INVOKE_DECLARED_CONSTRUCTORS))
            .accepts(hints);
        assertThat(predicates.onType(RedisRegionSpec.class)
            .withMemberCategories(MemberCategory.INVOKE_PUBLIC_METHODS, MemberCategory.INVOKE_DECLARED_CONSTRUCTORS))
            .accepts(hints);
    }
}
