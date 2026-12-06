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
import java.util.Objects;
import java.util.Optional;

import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Finds the {@code @GenerateApplication} class an entity under test
 * belongs to.
 *
 * <p>
 * An application declares its entities in one of two shapes: as records
 * nested inside the {@code @GenerateApplication} class, or as top-level
 * types compiled alongside it. The locator walks the entity's enclosing
 * types first — starting at the entity itself, since the application class
 * may be the one asking — and falls back to the round's root types. Every
 * application-wide setting a generated suite honours (the boot class, the
 * versioning strategy, the inherited {@code @GenerateTests} settings) is
 * read from the class this returns, so all of them agree on which
 * application an entity belongs to.
 * </p>
 *
 * {@snippet :
 * Optional<SourceType> application = GenerateApplicationLocator.locate(entity, roundTypes);
 *
 * application.ifPresent(app -> System.out.println("Entity belongs to " + app.qualifiedName()));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class GenerateApplicationLocator {

    /** FQN of the framework {@code @GenerateApplication} annotation. */
    public static final String GENERATE_APPLICATION_FQN = "dev.daymor.ultimanexus.jvm.annotation.GenerateApplication";

    private GenerateApplicationLocator() {

        // Not instantiable
    }

    /**
     * Returns the {@code @GenerateApplication} class the entity belongs to.
     *
     * {@snippet :
     *
     * SourceType application = GenerateApplicationLocator.locate(entity, roundTypes).orElseThrow();
     * }
     *
     * @param  entity     the entity under test
     * @param  roundTypes every hand-written root type of the current round,
     *                    scanned when no enclosing type is the application
     * @return            the application class, or empty when the entity
     *                    belongs to no {@code @GenerateApplication}
     */
    public static Optional<SourceType> locate(final SourceType entity, final List<? extends SourceType> roundTypes) {

        Objects.requireNonNull(entity, "entity");
        Objects.requireNonNull(roundTypes, "roundTypes");
        final Optional<SourceType> enclosing = enclosing(entity);

        if (enclosing.isPresent()) {

            return enclosing;
        }
        return roundTypes.stream()
            .filter(type -> type.hasAnnotation(GENERATE_APPLICATION_FQN))
            .findFirst()
            .map(SourceType.class::cast);
    }

    private static Optional<SourceType> enclosing(final SourceType entity) {

        Optional<SourceType> current = Optional.of(entity);

        while (current.isPresent()) {

            if (current.get().hasAnnotation(GENERATE_APPLICATION_FQN)) {

                return current;
            }
            current = current.get().enclosingType();
        }
        return Optional.empty();
    }
}
