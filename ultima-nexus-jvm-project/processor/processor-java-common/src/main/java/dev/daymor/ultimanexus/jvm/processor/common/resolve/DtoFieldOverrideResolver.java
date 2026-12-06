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

package dev.daymor.ultimanexus.jvm.processor.common.resolve;

import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import dev.daymor.ultimanexus.jvm.annotation.DtoTarget;
import dev.daymor.ultimanexus.jvm.processor.common.DtoFieldOverride;
import dev.daymor.ultimanexus.jvm.processor.common.statemachine.SourceStateMachineResolver;
import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.source.SourceProperty;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Reads per-field {@code @DtoField} annotations off a source type
 * and resolves them into the {@link DtoFieldOverride} map consumed
 * by {@link DtoMembershipResolver}.
 *
 * <p>
 * The annotation may sit on a record component, a field, or a
 * constructor parameter; this resolver walks the source type's
 * enclosed fields and record components and reads the
 * {@code readOnly} / {@code writeOnly} / {@code only} /
 * {@code exclude} members into an override keyed by the field name.
 * Fields without {@code @DtoField} contribute no entry, so the
 * membership resolver falls back to its auto-default for them. The state
 * field of a {@code @StateMachine} is the one exception: it always resolves
 * read-only, since its value changes only through the machine's transitions.
 * </p>
 *
 * {@snippet :
 *
 * Map<String, DtoFieldOverride> overrides = DtoFieldOverrideResolver.resolve(sourceElement);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class DtoFieldOverrideResolver {

    /** Fully qualified name of the {@code @DtoField} annotation. */
    private static final String DTO_FIELD_FQN = "dev.daymor.ultimanexus.jvm.annotation.DtoField";

    /** {@code only} attribute name. */
    private static final String ONLY = "only";

    /** {@code exclude} attribute name. */
    private static final String EXCLUDE = "exclude";

    /** {@code readOnly} attribute name. */
    private static final String READ_ONLY = "readOnly";

    /** {@code writeOnly} attribute name. */
    private static final String WRITE_ONLY = "writeOnly";

    /**
     * The {@code only} value meaning "no restriction". A field declaring just
     * this is not narrowing its targets, so it carries no override.
     */
    private static final Set<DtoTarget> DEFAULT_ONLY = EnumSet.of(DtoTarget.ALL);

    private DtoFieldOverrideResolver() {

        // Not instantiable
    }

    /**
     * Resolves the {@code @DtoField} overrides declared on the given
     * declaration's properties, independently of the source language.
     *
     * @param  source the annotated declaration.
     * @return        a field-name to {@link DtoFieldOverride} map;
     *                empty when no property carries {@code @DtoField}.
     */
    public static Map<String, DtoFieldOverride> resolve(final SourceType source) {

        final Map<String, DtoFieldOverride> overrides = new LinkedHashMap<>();

        for (final SourceProperty property: source.properties()) {

            property.annotation(DTO_FIELD_FQN)
                .ifPresent(annotation -> overrides.put(property.simpleName(), overrideOf(annotation)));
        }
        // A state machine's state moves only through its transitions, so no request may carry it:
        // the field is response-only whatever @DtoField says about it.
        SourceStateMachineResolver.stateFieldOf(source)
            .ifPresent(field -> overrides.put(field, readOnly(overrides.getOrDefault(field, DtoFieldOverride.ABSENT))));
        return overrides;
    }

    private static DtoFieldOverride readOnly(final DtoFieldOverride declared) {

        return new DtoFieldOverride(declared.only(), declared.exclude(), true, declared.writeOnly());
    }

    private static DtoFieldOverride overrideOf(final SourceAnnotation annotation) {

        return new DtoFieldOverride(targets(annotation, ONLY, false), targets(annotation, EXCLUDE, true),
            annotation.booleanValue(READ_ONLY).orElse(false), annotation.booleanValue(WRITE_ONLY).orElse(false));
    }

    private static
        Set<DtoTarget> targets(final SourceAnnotation annotation, final String attribute, final boolean isExclude) {

        final Set<DtoTarget> result = EnumSet.noneOf(DtoTarget.class);

        for (final String value: annotation.enumArrayValue(attribute)) {

            result.add(DtoTarget.valueOf(value));
        }

        if (!isExclude && result.equals(DEFAULT_ONLY)) {

            return EnumSet.noneOf(DtoTarget.class);
        }
        return result;
    }
}
