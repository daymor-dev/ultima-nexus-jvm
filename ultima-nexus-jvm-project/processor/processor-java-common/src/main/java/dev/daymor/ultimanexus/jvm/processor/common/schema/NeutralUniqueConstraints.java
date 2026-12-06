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

package dev.daymor.ultimanexus.jvm.processor.common.schema;

import java.util.ArrayList;
import java.util.List;

import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationExtensions;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Resolves an entity's unique constraints into backend-neutral metadata.
 *
 * <p>
 * Uniqueness used to be resolved only where the JPA entity was emitted, which
 * meant a declared constraint reached the generated {@code @Table} annotation
 * and never the generated migration. An application that migrates with Flyway
 * or Liquibase — the framework's own default — therefore got the declaration
 * without the constraint, and a reactive application, which has no JPA entity
 * at all, got nothing. Resolving it here instead gives every backend the same
 * answer from one place.
 * </p>
 *
 * {@snippet :
 *
 * PersistenceConfig withConstraints = SourcePersistenceConfigReader.read(source)
 *     .withUniqueConstraints(NeutralUniqueConstraints.resolve(source, environment));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class NeutralUniqueConstraints {

    /** The size of a non-compound business key. */
    private static final int SINGLE_FIELD = 1;

    private NeutralUniqueConstraints() {

        // Not instantiable
    }

    /**
     * Resolves every unique constraint the entity declares.
     *
     * <p>
     * Covers all three spellings, because they mean the same thing to a table:
     * a field marked {@code @Unique} (alone or grouped), a
     * {@code @Schema(uniqueConstraints = ...)} declaration, and the business key,
     * whose whole purpose is to identify a row uniquely to a human.
     * </p>
     *
     * @param  type        the annotated entity type.
     * @param  environment the processing environment used for diagnostics.
     * @param  extensions  the registered persistence extensions, consulted for a
     *                     backend's own business-key annotation.
     * @return             the constraints, empty when the entity declares none.
     */
    public static List<PersistenceConfig.UniqueConstraintDefinition> resolve(
        final SourceType type, final SourceEnvironment environment, final EntityGenerationExtensions extensions) {

        final BusinessKeyConfig businessKey = BusinessKeyConfigResolver.resolve(type, extensions);
        final SchemaConfig schema = SchemaConfigResolver.resolve(type, environment, businessKey);
        final List<PersistenceConfig.UniqueConstraintDefinition> resolved
            = new ArrayList<>(schema.uniqueConstraints().size());

        for (final SchemaConfig.UniqueConstraintDefinition constraint: schema.uniqueConstraints()) {

            resolved.add(new PersistenceConfig.UniqueConstraintDefinition(constraint.name(), constraint.columns()));
        }
        addBusinessKey(resolved, businessKey);

        return List.copyOf(resolved);
    }

    /**
     * Adds the single-field business key as a unique constraint when the
     * resolver has not already emitted one covering it.
     *
     * <p>
     * A compound business key is already merged into the schema constraints by
     * the resolver; a single-field one is not, because on the JPA path
     * {@code @NaturalId} carried the uniqueness implicitly. Nothing carries it
     * on any other path, so it is stated here.
     * </p>
     *
     * @param resolved    the constraints resolved so far, added to in place.
     * @param businessKey the entity's business-key configuration.
     */
    private static void addBusinessKey(
        final List<PersistenceConfig.UniqueConstraintDefinition> resolved, final BusinessKeyConfig businessKey) {

        final List<String> fields = businessKey.fieldNames();

        if (fields.size() != SINGLE_FIELD || covers(resolved, fields)) {

            return;
        }
        resolved.add(new PersistenceConfig.UniqueConstraintDefinition("", fields));
    }

    /**
     * Whether a constraint over exactly the given columns is already present.
     *
     * @param  resolved the constraints resolved so far.
     * @param  columns  the columns to look for.
     * @return          whether an equivalent constraint already exists.
     */
    private static
        boolean covers(final List<PersistenceConfig.UniqueConstraintDefinition> resolved, final List<String> columns) {

        for (final PersistenceConfig.UniqueConstraintDefinition constraint: resolved) {

            if (constraint.columns().equals(columns)) {

                return true;
            }
        }

        return false;
    }
}
