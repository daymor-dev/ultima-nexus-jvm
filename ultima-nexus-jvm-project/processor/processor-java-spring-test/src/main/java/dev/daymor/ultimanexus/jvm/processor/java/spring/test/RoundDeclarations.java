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

import com.squareup.javapoet.ClassName;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationExtensions;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * The declarations of the current round, read the way the entity generator
 * reads them.
 *
 * <p>
 * A suite that reaches past its own entity — a link test seeding the row the
 * association points at — resolves the other entity from here, with the same
 * vendor extensions the entity generator applies, so the suite and the
 * generated application agree on that entity's shape.
 * </p>
 *
 * {@snippet :
 * RoundDeclarations round = new RoundDeclarations(roundTypes, environment, extensions);
 *
 * round.metadataOf(ClassName.get("com.acme", "Course"))
 *     .ifPresent(course -> System.out.println(course.entitySimpleName()));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class RoundDeclarations {

    /** The declarations of the current round. */
    private final List<SourceType> types;

    /** The host compiler services the declarations are read through. */
    private final SourceEnvironment environment;

    /** The vendor extensions the entity generator applies. */
    private final EntityGenerationExtensions extensions;

    /**
     * Creates the round view, defensively copying the declarations.
     *
     * @param types       the declarations of the current round
     * @param environment the source environment
     * @param extensions  the vendor extensions the entity generator applies
     */
    public RoundDeclarations(
        final List<? extends SourceType> types, final SourceEnvironment environment,
        final EntityGenerationExtensions extensions) {

        this.types = List.copyOf(types);
        this.environment = Objects.requireNonNull(environment, "environment");
        this.extensions = Objects.requireNonNull(extensions, "extensions");
    }

    /**
     * Returns the host compiler services the round is read through.
     *
     * @return the source environment
     */
    SourceEnvironment sourceEnvironment() {

        return environment;
    }

    /**
     * Resolves the metadata of the round's declaration with the given type.
     *
     * {@snippet :
     *
     * Optional<EntityMetadata> target = round.metadataOf(relationship.targetSourceType());
     * }
     *
     * @param  type the source type to resolve
     * @return      the declaration's metadata, or empty when the type is not
     *              declared in this round or carries no generated stack
     */
    public Optional<EntityMetadata> metadataOf(final ClassName type) {

        return types.stream()
            .filter(candidate -> candidate.className().equals(type))
            .findFirst()
            .map(candidate -> TestEntityMetadataResolver.resolve(candidate, environment, extensions));
    }
}
