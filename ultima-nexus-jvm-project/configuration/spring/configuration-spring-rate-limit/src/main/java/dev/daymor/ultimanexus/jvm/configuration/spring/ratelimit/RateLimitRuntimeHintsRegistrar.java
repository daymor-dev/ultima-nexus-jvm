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

import org.jspecify.annotations.Nullable;
import org.springframework.aot.hint.MemberCategory;
import org.springframework.aot.hint.RuntimeHints;
import org.springframework.aot.hint.RuntimeHintsRegistrar;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.RateLimited;

/**
 * GraalVM {@link RuntimeHintsRegistrar} that registers reflection
 * metadata for the framework's runtime-retained {@link RateLimited}
 * marker.
 *
 * <p>
 * The servlet {@code RateLimitInterceptor} and the reactive
 * {@code ReactiveRateLimitWebFilter} read {@link RateLimited} at request
 * time via {@code HandlerMethod#getMethodAnnotation} /
 * {@code Class#getAnnotation} and invoke its {@code value()},
 * {@code keyBy()}, {@code tier()}, {@code burst()}, and
 * {@code onExceed()} attributes to reconstruct the rate-limit policy.
 * Native image requires the annotation type and its declared
 * attribute methods to be reachable for those calls to succeed, so
 * the type is registered with
 * {@link MemberCategory#INVOKE_DECLARED_METHODS}.
 * </p>
 *
 * <p>
 * Registered via {@code META-INF/spring/aot.factories} so Spring
 * Boot's AOT processing invokes it during native-image build. The
 * generated controllers carrying {@code @RateLimited} are component
 * classes Spring AOT already makes reachable, so they are not
 * enumerated here.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    RateLimitCoreAutoConfig
 * @since  0.9.0
 */
public final class RateLimitRuntimeHintsRegistrar implements RuntimeHintsRegistrar {

    @Override
    public void registerHints(final RuntimeHints hints, final @Nullable ClassLoader classLoader) {

        hints.reflection().registerType(RateLimited.class, MemberCategory.INVOKE_DECLARED_METHODS);
    }
}
