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
import org.jspecify.annotations.Nullable;
import org.springframework.aot.hint.MemberCategory;
import org.springframework.aot.hint.RuntimeHints;
import org.springframework.aot.hint.RuntimeHintsRegistrar;

import dev.daymor.ultimanexus.jvm.annotation.Logged;

/**
 * GraalVM {@link RuntimeHintsRegistrar} that registers reflection
 * metadata for the runtime-retained annotations the framework's
 * observation convention reads at request time.
 *
 * <p>
 * Two annotation types are covered, both read reflectively by
 * {@code FrameworkObservationConvention}:
 * </p>
 * <ol>
 * <li>The framework's {@link Logged} annotation, inspected via
 * {@code Logged.class.getMethod(attribute).invoke(logged)} to decide
 * whether the annotation explicitly overrode an attribute.</li>
 * <li>Micrometer's {@link Observed} annotation, which the generator
 * emits onto each observed service and the convention reads back via
 * {@code target.getClass().getAnnotation(Observed.class)} (then
 * {@code observed.name()}) to derive the span-name prefix. Micrometer
 * ships no native-image hint for its own annotation, so the framework
 * registers it here.</li>
 * </ol>
 *
 * <p>
 * Both are registered with
 * {@link MemberCategory#INVOKE_DECLARED_METHODS} because the
 * convention invokes their attribute accessors, and native image
 * requires both the annotation type and its declared methods to be
 * reachable for {@code getAnnotation} plus the accessor call to
 * succeed.
 * </p>
 *
 * <p>
 * Registered via {@code META-INF/spring/aot.factories} so Spring
 * Boot's AOT processing invokes it during native-image build. The
 * registrar is co-located with the observation configuration that
 * owns the reflective read; it does not enumerate generated services,
 * which Spring AOT registers automatically as component-scanned beans.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    ObservationAutoConfig
 * @since  0.9.0
 */
public final class ObservationRuntimeHintsRegistrar implements RuntimeHintsRegistrar {

    @Override
    public void registerHints(final RuntimeHints hints, final @Nullable ClassLoader classLoader) {

        hints.reflection()
            .registerType(Logged.class, MemberCategory.INVOKE_DECLARED_METHODS)
            .registerType(Observed.class, MemberCategory.INVOKE_DECLARED_METHODS);
    }
}
