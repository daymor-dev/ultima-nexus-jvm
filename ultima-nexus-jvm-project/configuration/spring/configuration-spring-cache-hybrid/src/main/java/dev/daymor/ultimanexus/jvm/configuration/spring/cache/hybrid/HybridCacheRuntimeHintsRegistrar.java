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

import org.jspecify.annotations.Nullable;
import org.springframework.aot.hint.MemberCategory;
import org.springframework.aot.hint.RuntimeHints;
import org.springframework.aot.hint.RuntimeHintsRegistrar;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.cache.hybrid.HybridCache;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.cache.hybrid.InvalidationMessage;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.cache.hybrid.NearCacheInvalidationListener;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.cache.hybrid.NearCacheInvalidationPublisher;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.cache.hybrid.TwoTierCacheManager;

/**
 * GraalVM {@link RuntimeHintsRegistrar} that registers reflection
 * hints for the framework's hybrid two-tier cache pub/sub stack:
 * {@link TwoTierCacheManager},
 * {@link HybridCache},
 * {@link InvalidationMessage},
 * {@link NearCacheInvalidationPublisher},
 * {@link NearCacheInvalidationListener},
 * and Spring Data Redis'
 * {@link RedisMessageListenerContainer}.
 *
 * <p>
 * {@code InvalidationMessage} is wire-format-encoded as a string
 * ({@code <origin>|<region>|<key|*>}) rather than serialised via
 * Java's {@code ObjectOutputStream}, so no serialisation hints are
 * required — only reflection on public methods and constructors so
 * the AOT-generated code can construct, decode, and dispatch the
 * messages at native-image runtime.
 * </p>
 *
 * <p>
 * Registered via {@code META-INF/spring/aot.factories}.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class HybridCacheRuntimeHintsRegistrar implements RuntimeHintsRegistrar {

    @Override
    public void registerHints(final RuntimeHints hints, final @Nullable ClassLoader classLoader) {

        hints.reflection()
            .registerType(TwoTierCacheManager.class, MemberCategory.INVOKE_PUBLIC_METHODS,
                MemberCategory.INVOKE_DECLARED_CONSTRUCTORS)
            .registerType(HybridCache.class, MemberCategory.INVOKE_PUBLIC_METHODS,
                MemberCategory.INVOKE_DECLARED_CONSTRUCTORS)
            .registerType(InvalidationMessage.class, MemberCategory.INVOKE_PUBLIC_METHODS,
                MemberCategory.INVOKE_DECLARED_CONSTRUCTORS)
            .registerType(NearCacheInvalidationPublisher.class, MemberCategory.INVOKE_PUBLIC_METHODS,
                MemberCategory.INVOKE_DECLARED_CONSTRUCTORS)
            .registerType(NearCacheInvalidationListener.class, MemberCategory.INVOKE_PUBLIC_METHODS,
                MemberCategory.INVOKE_DECLARED_CONSTRUCTORS)
            .registerType(RedisMessageListenerContainer.class, MemberCategory.INVOKE_PUBLIC_METHODS,
                MemberCategory.INVOKE_DECLARED_CONSTRUCTORS);
    }
}
