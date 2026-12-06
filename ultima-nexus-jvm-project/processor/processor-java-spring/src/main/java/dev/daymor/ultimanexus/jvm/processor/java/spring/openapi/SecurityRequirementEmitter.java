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

package dev.daymor.ultimanexus.jvm.processor.java.spring.openapi;

import com.squareup.javapoet.AnnotationSpec;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.internal.Internal;
import dev.daymor.ultimanexus.jvm.processor.common.openapi.ApiSecurityConfig;

/**
 * Builds a Swagger Core {@code @SecurityRequirement} annotation
 * pointing at the resolved
 * {@link ApiSecurityConfig#defaultSchemeName() default scheme}.
 *
 * <p>
 * The controller weave stamps the returned annotation on every
 * generated handler method whose entity carries {@code @Secured}.
 * Returns {@code null} when {@link ApiSecurityConfig#enabled()} is
 * {@code false} — no per-operation security metadata is added even
 * when entities carry {@code @Secured} (the framework's annotation
 * processor emits a separate compile-time warning telling the user
 * to add {@code @ApiSecurity}).
 * </p>
 *
 * @author Malcolm Rozé
 * @see    ApiSecurityConfig
 * @see    SecuritySchemeEmitter
 * @since  0.9.0
 */
@Internal
public final class SecurityRequirementEmitter {

    /** {@code @SecurityRequirement.name} attribute name. */
    private static final String NAME = "name";

    private SecurityRequirementEmitter() {

        // Not instantiable
    }

    /**
     * Builds the {@code @SecurityRequirement} annotation for the
     * supplied config; returns {@code null} when no per-operation
     * requirement should be emitted.
     *
     * @param  config the resolved API security config.
     * @return        the annotation spec, or {@code null} when
     *                {@link ApiSecurityConfig#enabled()} is
     *                {@code false}.
     */
    public static @Nullable AnnotationSpec build(final ApiSecurityConfig config) {

        if (!config.enabled()) {

            return null;
        }
        return AnnotationSpec.builder(SpringOpenApiClassNames.SECURITY_REQUIREMENT)
            .addMember(NAME, "$S", config.defaultSchemeName())
            .build();
    }
}
