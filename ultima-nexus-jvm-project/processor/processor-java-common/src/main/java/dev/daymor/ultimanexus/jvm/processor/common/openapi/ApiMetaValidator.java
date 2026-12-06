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

import java.time.LocalDate;
import java.time.format.DateTimeParseException;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Cross-field validator for {@link ApiMetaConfig}. Surfaces
 * configuration errors at compile time via
 * {@link javax.annotation.processing.Messager#printMessage}, attaching every diagnostic to the
 * source {@code @ApiMeta} annotation when available so the IDE
 * underlines the offending attribute.
 *
 * <p>
 * Validations enforced:
 * </p>
 * <ul>
 * <li>{@code version} must be greater than or equal to {@code 1}.</li>
 * <li>{@code deprecatedSince} and {@code sunsetAt} must be valid
 * ISO-8601 dates (year-month-day) when set.</li>
 * <li>{@code sunsetAt} must be greater than or equal to
 * {@code deprecatedSince} when both are set (per RFC 8594).</li>
 * </ul>
 *
 * @author Malcolm Rozé
 * @see    ApiMetaConfig
 * @since  0.9.0
 */
// PMD reads the compiler-diagnostic error(..) calls below as unguarded logger calls.
@SuppressWarnings("PMD.GuardLogStatement")
public final class ApiMetaValidator {

    /** Diagnostic prefix for surfaced errors. */
    private static final String PREFIX = "@ApiMeta: ";

    /** Minimum accepted {@code @ApiMeta.version} value (1 == unversioned URL shape). */
    private static final int MIN_VERSION = 1;

    private ApiMetaValidator() {

        // Not instantiable
    }

    /**
     * Resolves the type's API metadata and validates it in one step.
     *
     * <p>
     * Every caller that resolves this configuration validates it immediately,
     * so the pair lives here rather than being restated at each processor.
     * </p>
     *
     * {@snippet :
     *
     * ApiMetaConfig apiMeta = ApiMetaValidator.resolveAndValidate(sourceType, environment);
     * }
     *
     * @param  sourceType  the source type carrying the annotation.
     * @param  environment the sink diagnostics are surfaced through.
     * @return             the resolved and validated configuration.
     */
    public static ApiMetaConfig resolveAndValidate(final SourceType sourceType, final SourceEnvironment environment) {

        final ApiMetaConfig config = ApiMetaResolver.resolve(sourceType);
        validate(config, sourceType, environment);
        return config;
    }

    /**
     * Validates the given config against the source type element.
     * Emits errors via {@code messager} for any rule violation;
     * silently passes when {@link ApiMetaConfig#enabled()} is
     * {@code false}.
     *
     * @param config      the resolved config to validate.
     * @param sourceType  the source type carrying the
     *                    {@code @ApiMeta} annotation.
     * @param environment the sink diagnostics are surfaced through.
     */
    public static
        void validate(final ApiMetaConfig config, final SourceType sourceType, final SourceEnvironment environment) {

        if (!config.enabled()) {

            return;
        }
        validateVersion(config, sourceType, environment);
        validateDates(config, sourceType, environment);
    }

    private static void validateVersion(
        final ApiMetaConfig config, final SourceType sourceType, final SourceEnvironment environment) {

        if (config.versioning().version() < MIN_VERSION) {

            environment.error(
                PREFIX + "version must be >= " + MIN_VERSION + " (got " + config.versioning().version() + ')',
                sourceType);
        }
    }

    private static void validateDates(
        final ApiMetaConfig config, final SourceType sourceType, final SourceEnvironment environment) {

        final String deprecatedSince = config.deprecation().deprecatedSince();
        final String sunsetAt = config.deprecation().sunsetAt();
        final LocalDate parsedDeprecated = parseIsoDate(deprecatedSince, "deprecatedSince", sourceType, environment);
        final LocalDate parsedSunset = parseIsoDate(sunsetAt, "sunsetAt", sourceType, environment);

        if (parsedDeprecated != null && parsedSunset != null && parsedSunset.isBefore(parsedDeprecated)) {

            environment.error(PREFIX
                + "sunsetAt ("
                + sunsetAt
                + ") must not be earlier than deprecatedSince ("
                + deprecatedSince
                + ")", sourceType);
        }
    }

    private static @Nullable LocalDate parseIsoDate(
        final String value, final String attributeName, final SourceType sourceType,
        final SourceEnvironment environment) {

        if (value.isEmpty()) {

            return null;
        }

        try {

            return LocalDate.parse(value);
        } catch (final DateTimeParseException ex) {

            environment.error(PREFIX + attributeName + " must be an ISO-8601 date (yyyy-MM-dd), got '" + value + '\'',
                sourceType);
            return null;
        }
    }
}
