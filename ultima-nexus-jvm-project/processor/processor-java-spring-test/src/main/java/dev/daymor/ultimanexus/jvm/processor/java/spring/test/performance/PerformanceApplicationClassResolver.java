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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.performance;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.squareup.javapoet.ClassName;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.codegen.ApplicationClassOption;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.GenerateApplicationLocator;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Resolves the bootable {@code @SpringBootApplication} class a
 * generated {@code {Entity}PT} must start through
 * {@code SpringApplication.run(...)}.
 *
 * <p>
 * Unlike the functional tier — whose generated classes carry
 * {@code @SpringBootTest} and let Spring auto-discover the
 * application from the classpath — a JMH benchmark boots the
 * context explicitly and therefore needs a concrete class
 * reference. The resolver covers the two consumer shapes:
 * </p>
 * <ul>
 * <li><strong>{@code @GenerateApplication}</strong> — the runtime
 * boot class is the {@code @SpringBootApplication} the application
 * processor <em>generates</em> alongside the annotated type, named
 * from {@code applicationName()} or the annotated type's simple
 * name plus an {@code Application} suffix, in the same package. The
 * holder is found either by walking up the entity's enclosing types
 * (inner-record entities) or by scanning the round's root types
 * (top-level entities compiled alongside the application).</li>
 * <li><strong>Plain {@code @SpringBootApplication}</strong> — a
 * hand-written main class found among the round's root types;
 * used directly.</li>
 * </ul>
 *
 * <p>
 * When neither shape resolves a class, the generated PT cannot
 * boot, so the performance suite is skipped and a diagnostic asks
 * the consumer to point the benchmark at their application.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class PerformanceApplicationClassResolver {

    /** The build option naming a main class no hand-written type declares. */
    public static final String APPLICATION_CLASS_OPTION = ApplicationClassOption.OPTION;

    /** FQN of the {@code @SpringBootApplication} stereotype. */
    private static final String SPRING_BOOT_APPLICATION_FQN
        = "org.springframework.boot.autoconfigure.SpringBootApplication";

    /** Suffix appended to the annotated type's name when {@code applicationName()} is empty. */
    private static final String APPLICATION_SUFFIX = "Application";

    /** {@code @GenerateApplication.applicationName} attribute name. */
    private static final String APPLICATION_NAME_ATTR = "applicationName";

    private PerformanceApplicationClassResolver() {

        // Not instantiable
    }

    /**
     * Resolves the boot-application class reference for the entity
     * under test.
     *
     * @param  entity     the {@code @GenerateTests} entity element
     * @param  roundTypes every hand-written type element in the
     *                    current round — scanned for a plain
     *                    {@code @SpringBootApplication} when the
     *                    entity is not enclosed by
     *                    {@code @GenerateApplication}
     * @param  options    the processor options; the main class named by
     *                    {@code -Aultimanexus.application.class} is
     *                    used when no {@code @GenerateApplication}
     *                    encloses the entity, since the application
     *                    processor generates that class and no
     *                    hand-written type declares it
     * @return            the boot-application class, or {@code null}
     *                    when none can be resolved
     */
    public static @Nullable ClassName resolve(
        final SourceType entity, final List<? extends SourceType> roundTypes, final Map<String, String> options) {

        final Optional<SourceType> application = GenerateApplicationLocator.locate(entity, roundTypes);

        if (application.isPresent()) {

            return generatedApplicationClass(application.get());
        }
        final Optional<ClassName> named = ApplicationClassOption.from(options);

        if (named.isPresent()) {

            return named.get();
        }
        return resolveFromSpringBootApplication(roundTypes);
    }

    private static ClassName generatedApplicationClass(final SourceType appType) {

        final String configured = appType.annotation(GenerateApplicationLocator.GENERATE_APPLICATION_FQN)
            .flatMap(annotation -> annotation.stringValue(APPLICATION_NAME_ATTR))
            .orElse("");
        final String simpleName;

        if (configured.isEmpty()) {

            simpleName = appType.simpleName() + APPLICATION_SUFFIX;
        } else {

            simpleName = configured;
        }
        return ClassName.get(appType.packageName(), simpleName);
    }

    private static @Nullable ClassName resolveFromSpringBootApplication(final List<? extends SourceType> roundTypes) {

        for (final SourceType type: roundTypes) {

            if (type.hasAnnotation(SPRING_BOOT_APPLICATION_FQN)) {

                return type.className();
            }
        }
        return null;
    }
}
