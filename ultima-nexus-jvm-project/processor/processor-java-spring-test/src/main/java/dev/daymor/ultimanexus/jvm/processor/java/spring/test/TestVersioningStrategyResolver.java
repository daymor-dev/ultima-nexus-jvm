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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test;

import java.util.List;
import java.util.Optional;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.openapi.ApiInfoConfig;
import dev.daymor.ultimanexus.jvm.processor.common.openapi.ApiInfoResolver;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Resolves the application-wide API-versioning strategy that governs
 * a generated test suite. The strategy is declared once on the
 * application's {@code @ApiInfo(versioning = ...)}; the test
 * generator needs it to decide whether a versioned entity's reads
 * advertise a {@code Vary: Accept} header (only under the
 * {@code MEDIA_TYPE} strategy).
 *
 * <p>
 * The application class is found the same way the performance tier
 * locates its boot class: an enclosing {@code @GenerateApplication}
 * (inner-record entities), a round {@code @GenerateApplication}, or a
 * round {@code @SpringBootApplication} (hand-written applications).
 * When none is found, or the application carries no {@code @ApiInfo},
 * the framework default {@link ApiInfoConfig.Metadata#STRATEGY_URL}
 * applies.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    ApiInfoResolver
 * @since  0.9.0
 */
@SuppressWarnings("PMD.TestClassWithoutTestCases")
public final class TestVersioningStrategyResolver {

    /** FQN of the {@code @SpringBootApplication} stereotype. */
    private static final String SPRING_BOOT_APPLICATION_FQN
        = "org.springframework.boot.autoconfigure.SpringBootApplication";

    private TestVersioningStrategyResolver() {

        // Not instantiable
    }

    /**
     * Resolves the application-wide versioning strategy name for the
     * entity under test.
     *
     * @param  entity     the {@code @GenerateTests} entity element
     * @param  roundTypes every hand-written type element in the
     *                    current round — scanned for the application
     *                    class when the entity is not enclosed by
     *                    {@code @GenerateApplication}
     * @return            one of {@code URL}, {@code HEADER},
     *                    {@code MEDIA_TYPE}, {@code PARAM}; defaults
     *                    to {@code URL}
     */
    public static String resolve(final SourceType entity, final List<? extends SourceType> roundTypes) {

        final SourceType appElement = resolveAppElement(entity, roundTypes);

        if (appElement == null) {

            return ApiInfoConfig.Metadata.STRATEGY_URL;
        }
        final ApiInfoConfig apiInfo = ApiInfoResolver.resolve(appElement);
        return apiInfo.metadata().versioningStrategy();
    }

    private static @Nullable
        SourceType resolveAppElement(final SourceType entity, final List<? extends SourceType> roundTypes) {

        final Optional<SourceType> application = GenerateApplicationLocator.locate(entity, roundTypes);

        if (application.isPresent()) {

            return application.get();
        }
        return roundApplication(roundTypes);
    }

    private static @Nullable SourceType roundApplication(final List<? extends SourceType> roundTypes) {

        for (final SourceType type: roundTypes) {

            if (type.hasAnnotation(SPRING_BOOT_APPLICATION_FQN)) {

                return type;
            }
        }
        return null;
    }
}
