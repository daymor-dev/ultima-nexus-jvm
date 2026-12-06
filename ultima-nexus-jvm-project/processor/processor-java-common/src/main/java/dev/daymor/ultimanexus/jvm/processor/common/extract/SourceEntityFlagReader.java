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

package dev.daymor.ultimanexus.jvm.processor.common.extract;

import java.util.List;
import java.util.Optional;

import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Reads a boolean flag ({@code softDelete}, {@code versioned}) from the nested {@code @EntityConfig} of a target
 * type's framework-owned generator annotation.
 *
 * <p>
 * A relationship to a soft-deleted target must filter the removed rows out, and a relationship to a versioned target
 * must map the target's version as a read-only reference, so the flag is read from the target rather than from the
 * property that points at it. The enclosing type is consulted too, because a type driven by an enclosing
 * {@code @GenerateApplication} carries the flag on that application's defaults.
 * </p>
 *
 * {@snippet :
 *
 * boolean filtered = SourceEntityFlagReader.isSoftDeleteOnTarget(targetType);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class SourceEntityFlagReader {

    /** The entity-level query annotation. */
    private static final String QUERYABLE_FQN = "dev.daymor.ultimanexus.jvm.annotation.Queryable";

    /** The {@code @Queryable} attribute switching the filtered read on. */
    private static final String FILTERABLE_ATTR = "filterable";

    /** The {@code EntityConfig} attribute holding the soft-delete flag. */
    private static final String SOFT_DELETE_ATTR = "softDelete";

    /** The {@code EntityConfig} attribute holding the optimistic-lock flag. */
    private static final String VERSIONED_ATTR = "versioned";

    /** The attribute names under which a generator annotation nests its config. */
    private static final List<String> CONFIG_ATTRS = List.of("entity", "value", "defaults");

    private SourceEntityFlagReader() {

        // Not instantiable
    }

    /**
     * Reports whether the target type generates a soft-deletable entity.
     *
     * @param  target the relationship's target type
     * @return        {@code true} when soft delete is enabled on the target
     */
    static boolean isSoftDeleteOnTarget(final SourceType target) {

        return isEnabledOnTarget(target, SOFT_DELETE_ATTR);
    }

    /**
     * Reports whether the target type generates a versioned entity.
     *
     * @param  target the relationship's target type
     * @return        {@code true} when the target is {@code versioned}
     */
    static boolean isVersionedOnTarget(final SourceType target) {

        return isEnabledOnTarget(target, VERSIONED_ATTR);
    }

    /**
     * Reports whether the target type serves a filtered read.
     *
     * @param  target the relationship's target type
     * @return        {@code true} when the target is {@code @Queryable(filterable = true)}
     */
    static boolean isFilterableOnTarget(final SourceType target) {

        return target.annotation(QUERYABLE_FQN)
            .flatMap(queryable -> queryable.booleanValue(FILTERABLE_ATTR))
            .orElse(Boolean.FALSE);
    }

    private static boolean isEnabledOnTarget(final SourceType target, final String attribute) {

        return readFromAnnotations(target, attribute)
            || target.enclosingType().filter(type -> readFromAnnotations(type, attribute)).isPresent();
    }

    private static boolean readFromAnnotations(final SourceType type, final String attribute) {

        return type.composedAnnotations()
            .stream()
            .filter(annotation -> SourcePropertyAnalyzer.isFrameworkEntityAnnotation(annotation.qualifiedName()))
            .findFirst()
            .filter(generator -> readFromEntityConfig(generator, attribute))
            .isPresent();
    }

    private static boolean readFromEntityConfig(final SourceAnnotation generator, final String attribute) {

        return CONFIG_ATTRS.stream()
            .map(generator::annotationValue)
            .flatMap(Optional::stream)
            .findFirst()
            .flatMap(config -> config.booleanValue(attribute))
            .orElse(false);
    }
}
