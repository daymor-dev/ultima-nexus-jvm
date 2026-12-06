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

package dev.daymor.ultimanexus.jvm.processor.common.querying;

import java.util.Optional;

import dev.daymor.ultimanexus.jvm.processor.common.resolve.SourceTriggerBundles;
import dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationExtensions;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceTypeRef;

/**
 * Recognises the type a relationship points at as a generated entity.
 *
 * <p>
 * A type qualifies by carrying a generation trigger itself, by being declared
 * inside an application container, or by an extension claiming it. The
 * enclosing-type check accepts only the application trigger, because that is the
 * one annotation whose entities are written as nested types.
 * </p>
 *
 * <p>
 * A trigger counts whether it is written on the type or carried by a framework
 * annotation that bundles it — a type annotated {@code @CrudApi} is a generated
 * entity exactly as one annotated {@code @GenerateStack} is, so a relationship
 * pointing at either resolves the same way. Matching only the direct form would
 * make the bundling annotations second-class precisely where an entity is
 * referenced rather than declared.
 * </p>
 *
 * {@snippet :
 *
 * Optional<SourceType> target = SourceEntityTypeDetector.resolveEntityType(property.type(), extensions);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class SourceEntityTypeDetector {

    /** The entity generation trigger. */
    private static final String GENERATE_ENTITY_FQN = "dev.daymor.ultimanexus.jvm.annotation.GenerateEntity";

    /** The stack generation trigger. */
    private static final String GENERATE_STACK_FQN = "dev.daymor.ultimanexus.jvm.annotation.GenerateStack";

    /** The application generation trigger, read on the enclosing type. */
    private static final String GENERATE_APPLICATION_FQN = "dev.daymor.ultimanexus.jvm.annotation.GenerateApplication";

    private SourceEntityTypeDetector() {

        // Not instantiable
    }

    /**
     * Resolves the referenced type when it is a recognised entity.
     *
     * @param  typeRef    the referenced type, which may point at no declaration
     * @param  extensions the registered persistence extensions
     * @return            the entity declaration, or empty when it is not one
     */
    static Optional<SourceType> resolveEntityType(
        final SourceTypeRef typeRef, final EntityGenerationExtensions extensions) {

        return typeRef.declaration().filter(candidate -> isEntity(candidate, extensions));
    }

    /**
     * Indicates whether the declared type is a recognised entity.
     *
     * @param  candidate  the declaration to classify
     * @param  extensions the registered persistence extensions
     * @return            {@code true} when it is an entity
     */
    static boolean isEntity(final SourceType candidate, final EntityGenerationExtensions extensions) {

        return isFrameworkEntityType(candidate) || extensions.anyMatch(extension -> extension.isEntityType(candidate));
    }

    private static boolean isFrameworkEntityType(final SourceType candidate) {

        if (isDeclared(candidate, GENERATE_ENTITY_FQN) || isDeclared(candidate, GENERATE_STACK_FQN)) {

            return true;
        }
        return candidate.enclosingType()
            .filter(enclosing -> isDeclared(enclosing, GENERATE_APPLICATION_FQN))
            .isPresent();
    }

    private static boolean isDeclared(final SourceType type, final String annotationFqn) {

        return SourceTriggerBundles.carries(type, annotationFqn);
    }
}
