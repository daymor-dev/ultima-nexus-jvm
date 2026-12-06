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

import org.jspecify.annotations.Nullable;
import org.springframework.aot.hint.MemberCategory;
import org.springframework.aot.hint.RuntimeHints;
import org.springframework.aot.hint.RuntimeHintsRegistrar;
import org.springframework.data.redis.cache.RedisCache;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.serializer.JdkSerializationRedisSerializer;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.cache.redis.RedisCacheCustomizer;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.cache.redis.RedisRegionSpec;

/**
 * GraalVM {@link RuntimeHintsRegistrar} that registers the
 * reflection metadata Spring Data Redis' Lettuce-backed cache
 * stack needs at native-image runtime.
 *
 * <p>
 * Spring Boot 4's own Redis auto-configurations ship hints for the
 * Lettuce driver itself, so this registrar covers only the types
 * the framework constructs directly:
 * {@link RedisCacheManager},
 * {@link RedisCacheConfiguration},
 * {@link RedisCache},
 * {@link RedisRegionSpec},
 * {@link RedisCacheCustomizer},
 * and the {@link JdkSerializationRedisSerializer} fallback path
 * (used when the application has not configured a custom
 * serialiser).
 * </p>
 *
 * <p>
 * Registered via {@code META-INF/spring/aot.factories} so Spring
 * Boot's AOT processing invokes it during native-image build.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class RedisCacheRuntimeHintsRegistrar implements RuntimeHintsRegistrar {

    @Override
    public void registerHints(final RuntimeHints hints, final @Nullable ClassLoader classLoader) {

        hints.reflection()
            .registerType(RedisCacheManager.class, MemberCategory.INVOKE_PUBLIC_METHODS,
                MemberCategory.INVOKE_DECLARED_CONSTRUCTORS)
            .registerType(RedisCacheConfiguration.class, MemberCategory.INVOKE_PUBLIC_METHODS,
                MemberCategory.INVOKE_DECLARED_CONSTRUCTORS)
            .registerType(RedisCache.class, MemberCategory.INVOKE_PUBLIC_METHODS,
                MemberCategory.INVOKE_DECLARED_CONSTRUCTORS)
            .registerType(JdkSerializationRedisSerializer.class, MemberCategory.INVOKE_PUBLIC_METHODS,
                MemberCategory.INVOKE_DECLARED_CONSTRUCTORS)
            .registerType(RedisCacheCustomizer.class, MemberCategory.INVOKE_PUBLIC_METHODS,
                MemberCategory.INVOKE_DECLARED_CONSTRUCTORS)
            .registerType(RedisRegionSpec.class, MemberCategory.INVOKE_PUBLIC_METHODS,
                MemberCategory.INVOKE_DECLARED_CONSTRUCTORS);
    }
}
