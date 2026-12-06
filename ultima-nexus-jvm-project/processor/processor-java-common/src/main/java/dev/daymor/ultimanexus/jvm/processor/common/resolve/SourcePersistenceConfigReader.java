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

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig.SecondaryTableDefinition;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceProperty;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Reads {@code @Persistence} off a language-neutral type.
 *
 * <p>
 * Consumes every attribute the annotation exposes: {@code immutable},
 * {@code dynamicInsert}, {@code dynamicUpdate}, {@code listeners},
 * {@code secondaryTables}, and {@code restorable}.
 * </p>
 *
 * {@snippet :
 *
 * PersistenceConfig config = SourcePersistenceConfigReader.read(sourceType);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class SourcePersistenceConfigReader {

    /** The fully qualified name of the {@code @Persistence} annotation. */
    private static final String PERSISTENCE_FQN = "dev.daymor.ultimanexus.jvm.annotation.Persistence";

    /** The {@code immutable} attribute name. */
    private static final String IMMUTABLE_ATTR = "immutable";

    /** The {@code dynamicInsert} attribute name. */
    private static final String DYNAMIC_INSERT_ATTR = "dynamicInsert";

    /** The {@code dynamicUpdate} attribute name. */
    private static final String DYNAMIC_UPDATE_ATTR = "dynamicUpdate";

    /** The {@code listeners} attribute name. */
    private static final String LISTENERS_ATTR = "listeners";

    /** The {@code secondaryTables} attribute name. */
    private static final String SECONDARY_TABLES_ATTR = "secondaryTables";

    /** The {@code name} attribute on a secondary-table reference. */
    private static final String NAME_ATTR = "name";

    /** The {@code pkJoinColumn} attribute on a secondary-table reference. */
    private static final String PK_JOIN_COLUMN_ATTR = "pkJoinColumn";

    /** The {@code restorable} attribute name. */
    private static final String RESTORABLE_ATTR = "restorable";

    /** The fully qualified name of the {@code @InSecondaryTable} annotation. */
    private static final String IN_SECONDARY_TABLE_FQN = "dev.daymor.ultimanexus.jvm.annotation.InSecondaryTable";

    /** The {@code value} attribute of {@code @InSecondaryTable}. */
    private static final String VALUE_ATTR = "value";

    /** The separator of the declared tables a diagnostic lists. */
    private static final String LIST_SEPARATOR = ", ";

    /** The diagnostic raised when a non-soft-deleted entity asks to be restorable. */
    private static final String RESTORABLE_WITHOUT_SOFT_DELETE
        = "@Persistence(restorable = true) requires @EntityConfig(softDelete = true) — "
            + "a hard-deleted row cannot be restored.";

    private SourcePersistenceConfigReader() {

        // Not instantiable
    }

    /**
     * Reads the persistence configuration declared on the type.
     *
     * @param  type the annotated type
     * @return      the resolved config, or {@link PersistenceConfig#EMPTY} when
     *              the annotation is absent
     */
    public static PersistenceConfig read(final SourceType type) {

        final Optional<SourceAnnotation> annotation = type.annotation(PERSISTENCE_FQN);

        if (annotation.isEmpty()) {

            return PersistenceConfig.EMPTY;
        }
        final SourceAnnotation persistence = annotation.get();

        return new PersistenceConfig(persistence.booleanValue(IMMUTABLE_ATTR).orElse(false),
            persistence.booleanValue(DYNAMIC_INSERT_ATTR).orElse(false),
            persistence.booleanValue(DYNAMIC_UPDATE_ATTR).orElse(false), persistence.classArrayValue(LISTENERS_ATTR),
            secondaryTables(persistence), persistence.booleanValue(RESTORABLE_ATTR).orElse(false));
    }

    /**
     * Reports whether the type is annotated {@code @Persistence(immutable =
     * true)}.
     *
     * @param  type the annotated type
     * @return      {@code true} when the entity is immutable
     */
    public static boolean isImmutable(final SourceType type) {

        return type.annotation(PERSISTENCE_FQN)
            .flatMap(persistence -> persistence.booleanValue(IMMUTABLE_ATTR))
            .orElse(false);
    }

    /**
     * Validates the resolved config against the entity's flags and fields,
     * reporting an error for a combination that cannot work.
     *
     * <p>
     * {@code restorable = true} is meaningful only on a soft-deleted entity, so
     * the mismatch surfaces at compile time rather than at runtime. A field
     * marked {@code @InSecondaryTable} must name a table the entity declares in
     * {@code @Persistence(secondaryTables)}: the generated mapping would place
     * the column in a table the persistence provider does not know, and the
     * application would fail at startup. Each such field is reported on its own
     * declaration, naming the field, the table, and the declared tables.
     * </p>
     *
     * {@snippet :
     *
     * SourcePersistenceConfigReader.validate(config, flags, sourceType, environment);
     * }
     *
     * @param config      the resolved persistence config
     * @param flags       the entity-level persistence flags
     * @param type        the annotated type, used as the diagnostic's location
     * @param environment the environment the diagnostic is reported through
     */
    public static void validate(
        final PersistenceConfig config, final PersistenceFlags flags, final SourceType type,
        final SourceEnvironment environment) {

        if (config.restorable() && !flags.softDelete()) {

            environment.error(RESTORABLE_WITHOUT_SOFT_DELETE, type);
        }
        validateSecondaryTableRouting(config, type, environment);
    }

    private static void validateSecondaryTableRouting(
        final PersistenceConfig config, final SourceType type, final SourceEnvironment environment) {

        final List<String> declared = config.secondaryTables().stream().map(SecondaryTableDefinition::name).toList();

        for (final SourceProperty property: type.properties()) {

            final Optional<String> routed
                = property.annotation(IN_SECONDARY_TABLE_FQN).flatMap(routing -> routing.stringValue(VALUE_ATTR));

            if (routed.isPresent() && !declared.contains(routed.get())) {

                final String message = undeclaredSecondaryTable(type, property, routed.get(), declared);
                environment.error(message, property);
            }
        }
    }

    private static String undeclaredSecondaryTable(
        final SourceType type, final SourceProperty property, final String table, final List<String> declared) {

        final String declaredTables;

        if (declared.isEmpty()) {

            declaredTables = "none";
        } else {

            declaredTables = String.join(LIST_SEPARATOR, declared);
        }
        return "@InSecondaryTable(\""
            + table
            + "\") on field '"
            + property.simpleName()
            + "' of "
            + type.simpleName()
            + " names a table the entity does not declare as a secondary table "
            + "(declared secondary tables: "
            + declaredTables
            + "). Declare it with "
            + "@Persistence(secondaryTables = @SecondaryTableRef(name = \""
            + table
            + "\")), or route the field to one of the declared tables.";
    }

    private static List<SecondaryTableDefinition> secondaryTables(final SourceAnnotation persistence) {

        final List<SourceAnnotation> refs = persistence.annotationArrayValue(SECONDARY_TABLES_ATTR);
        final List<SecondaryTableDefinition> definitions = new ArrayList<>(refs.size());

        for (final SourceAnnotation ref: refs) {

            final String name = ref.stringValue(NAME_ATTR).orElse("");

            if (!name.isEmpty()) {

                definitions.add(new SecondaryTableDefinition(name, ref.stringValue(PK_JOIN_COLUMN_ATTR).orElse("")));
            }
        }
        return List.copyOf(definitions);
    }
}
