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

package dev.daymor.ultimanexus.jvm.processor.common.openapi;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Cross-field validator for {@link ApiSecurityConfig}. Surfaces
 * configuration errors at compile time via
 * {@link javax.annotation.processing.Messager#printMessage}, attaching every diagnostic to the
 * source {@code @ApiSecurity} annotation when available so the IDE
 * underlines the offending attribute.
 *
 * <p>
 * Validations enforced:
 * </p>
 * <ul>
 * <li>{@code schemes} must contain no duplicate entries — every
 * scheme key in {@code components.securitySchemes} must be
 * unique.</li>
 * <li>{@code defaultScheme}, when non-empty, must match one of
 * the {@link ApiSecurityConfig.Scheme#schemeName() scheme names}
 * declared in {@code schemes}.</li>
 * </ul>
 *
 * @author Malcolm Rozé
 * @see    ApiSecurityConfig
 * @since  0.9.0
 */
// PMD reads the compiler-diagnostic error(..) calls below as unguarded logger calls.
@SuppressWarnings("PMD.GuardLogStatement")
public final class ApiSecurityValidator {

    /** Diagnostic prefix for surfaced errors. */
    private static final String PREFIX = "@ApiSecurity: ";

    private ApiSecurityValidator() {

        // Not instantiable
    }

    /**
     * Validates the given config against the source type element.
     * Emits errors via {@code messager} for any rule violation;
     * silently passes when {@link ApiSecurityConfig#enabled()} is
     * {@code false}.
     *
     * @param config      the resolved config to validate.
     * @param sourceType  the source type carrying the
     *                    {@code @ApiSecurity} annotation.
     * @param environment the sink diagnostics are surfaced through.
     */
    public static void validate(
        final ApiSecurityConfig config, final SourceType sourceType, final SourceEnvironment environment) {

        if (!config.enabled()) {

            return;
        }
        validateNoDuplicateSchemes(config, sourceType, environment);
        validateDefaultSchemeKnown(config, sourceType, environment);
    }

    private static void validateNoDuplicateSchemes(
        final ApiSecurityConfig config, final SourceType sourceType, final SourceEnvironment environment) {

        final Set<ApiSecurityConfig.Scheme> seen = new LinkedHashSet<>();
        final List<ApiSecurityConfig.Scheme> duplicates = new ArrayList<>();

        for (final ApiSecurityConfig.Scheme scheme: config.schemes()) {

            if (!seen.add(scheme)) {

                duplicates.add(scheme);
            }
        }

        if (!duplicates.isEmpty()) {

            environment.error(PREFIX + "schemes contains duplicate entries: " + duplicates, sourceType);
        }
    }

    private static void validateDefaultSchemeKnown(
        final ApiSecurityConfig config, final SourceType sourceType, final SourceEnvironment environment) {

        final String defaultName = config.defaultSchemeName();

        if (defaultName.isEmpty()) {

            return;
        }

        for (final ApiSecurityConfig.Scheme scheme: config.schemes()) {

            if (defaultName.equals(scheme.schemeName())) {

                return;
            }
        }
        final List<String> declaredNames = config.schemes().stream().map(ApiSecurityConfig.Scheme::schemeName).toList();
        environment.error(
            PREFIX + "defaultScheme '" + defaultName + "' is not declared in schemes (declared: " + declaredNames + ')',
            sourceType);
    }
}
