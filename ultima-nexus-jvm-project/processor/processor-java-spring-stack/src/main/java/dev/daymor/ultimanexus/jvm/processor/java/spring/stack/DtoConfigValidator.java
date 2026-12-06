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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import com.squareup.javapoet.ClassName;

import dev.daymor.ultimanexus.jvm.processor.common.DtoConfig;
import dev.daymor.ultimanexus.jvm.processor.common.DtoTypology;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.filter.SpotBugsFilterWriter;
import dev.daymor.ultimanexus.jvm.processor.source.SourceElement;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;

/**
 * Compile-time validation helpers for the
 * {@code @GenerateDto} configuration. Currently checks the mutually
 * exclusive mapper-escape-hatch attributes
 * ({@code mapper} vs. {@code dtoMapper}/{@code entityMapper}) and
 * emits a warning when both shapes are set; the combined
 * {@code mapper} attribute wins and the split attributes are
 * silently ignored downstream.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class DtoConfigValidator {

    /** MapStruct's load of a value it has just proven null, reading into a record constructor. */
    private static final String KNOWN_NULL_LOAD = "NP_LOAD_OF_KNOWN_NULL_VALUE";

    /** MapStruct's second guard on a source it has already returned early for. */
    private static final String REDUNDANT_NULL_CHECK = "RCN_REDUNDANT_NULLCHECK_OF_NONNULL_VALUE";

    private DtoConfigValidator() {

        // Not instantiable
    }

    /**
     * Emits a warning when {@code @GenerateDto(mapper = ...)} is set
     * together with either {@code dtoMapper} or {@code entityMapper}.
     * The combined {@code mapper} takes precedence at the typology
     * level and the split attributes are silently ignored — flag this
     * to the user so they can pick one shape.
     *
     * @param dtoConfig   the resolved {@code @GenerateDto} config
     * @param origin      the user-annotated declaration
     * @param environment the environment the note is reported through
     */
    static void warnIfMapperAttributesConflict(
        final DtoConfig dtoConfig, final SourceElement origin, final SourceEnvironment environment) {

        final boolean combinedSet = !dtoConfig.mapperClass().isEmpty();
        final boolean splitSet = !dtoConfig.dtoMapperClass().isEmpty() || !dtoConfig.entityMapperClass().isEmpty();

        if (combinedSet && splitSet) {

            environment
                .note("@GenerateDto: 'mapper' attribute is set together with 'dtoMapper' and/or 'entityMapper' — "
                    + "the combined 'mapper' takes precedence and the split attributes are ignored. "
                    + "Set only one shape.", origin);
        }
    }

    /**
     * Registers the MapStruct-generated {@code {Entity}DtoMapperImpl}
     * for the {@code NP_LOAD_OF_KNOWN_NULL_VALUE} SpotBugs bug
     * pattern. MapStruct emits
     * {@code Type x = null; new Record(x, ...)} for every
     * {@code @Mapping(target = "id", ignore = true)} flow into a
     * record constructor, which trips SpotBugs on any record-shaped
     * domain consumed via the generated mapper. Only fires when the
     * framework is the one emitting the mapper interface — a
     * user-supplied {@code dtoMapper} / {@code mapper} class has no
     * MapStruct impl to filter.
     *
     * @param metadata     the entity metadata
     * @param filterWriter the SpotBugs filter writer to register the
     *                     exemption on
     */
    static void registerGeneratedDtoMapperImplFilter(
        final EntityMetadata metadata, final SpotBugsFilterWriter filterWriter) {

        final DtoTypology typology = metadata.naming().dtoTypology();

        if (typology.isSame()) {

            return;
        }
        final ClassName dtoMapperType = typology.dtoMapperType();

        if (dtoMapperType == null) {

            return;
        }

        if (!metadata.dtoContext().dtoConfig().effectiveDtoMapperClass().isEmpty()) {

            return;
        }
        final String impl = dtoMapperType.canonicalName() + "Impl";
        filterWriter.addClassWithBugPattern(impl, KNOWN_NULL_LOAD);
        // The same MapStruct shape the entity mapper carries, and removable on the same condition: a
        // stable MapStruct 1.7 reads jspecify and stops emitting the second, unreachable guard.
        filterWriter.addClassWithBugPattern(impl, REDUNDANT_NULL_CHECK);
    }
}
