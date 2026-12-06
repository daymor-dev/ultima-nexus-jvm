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

import org.jspecify.annotations.Nullable;
import org.springframework.aot.hint.MemberCategory;
import org.springframework.aot.hint.RuntimeHints;
import org.springframework.aot.hint.RuntimeHintsRegistrar;

import dev.daymor.ultimanexus.jvm.annotation.ProblemType;

/**
 * GraalVM {@link RuntimeHintsRegistrar} that registers reflection
 * metadata for the framework's runtime-retained {@link ProblemType}
 * annotation.
 *
 * <p>
 * The framework's {@code ProblemTypeResolver} reads {@link ProblemType}
 * at error-handling time via {@code Class#getAnnotation(Class)} and
 * invokes its {@code value()} attribute to derive the RFC 9457
 * {@code type} URI. Native image requires the annotation type and its
 * declared attribute methods to be reachable for those calls to
 * succeed, so the type is registered with
 * {@link MemberCategory#INVOKE_DECLARED_METHODS}.
 * </p>
 *
 * <p>
 * Registered via {@code META-INF/spring/aot.factories} so Spring
 * Boot's AOT processing invokes it during native-image build. The
 * registrar is co-located with the error-response configuration that
 * owns the reflective read; user exception types carrying
 * {@code @ProblemType} are component classes Spring AOT already makes
 * reachable, so they are not enumerated here.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    ErrorResponseAutoConfig
 * @since  0.9.0
 */
public final class ProblemTypeRuntimeHintsRegistrar implements RuntimeHintsRegistrar {

    @Override
    public void registerHints(final RuntimeHints hints, final @Nullable ClassLoader classLoader) {

        hints.reflection().registerType(ProblemType.class, MemberCategory.INVOKE_DECLARED_METHODS);
    }
}
