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
 * Resolves an entity's declared indexes into backend-neutral metadata.
 *
 * <p>
 * The peer of {@link NeutralUniqueConstraints}, and it exists for the same reason.
 * {@code @Indexed} used to be read only where the JPA entity was emitted, so it
 * reached the generated {@code @Table(indexes = ...)} and nothing else: an
 * application that migrates with Flyway — the framework's own default — got the
 * declaration without the index, and a reactive application, which has no JPA
 * entity at all, got nothing. Every lookup by the supposedly indexed column was
 * then a sequential scan, with no diagnostic to say so.
 * </p>
 *
 * <p>
 * A unique index is deliberately not returned here: it is already carried as a
 * unique constraint, which the renderer emits as a table-level clause, and
 * emitting both would create the same index twice under two names.
 * </p>
 *
 * {@snippet :
 *
 * PersistenceConfig withIndexes = SourcePersistenceConfigReader.read(source)
 *     .withIndexes(NeutralIndexes.resolve(source, environment, extensions));
 * }
 *
 * @author Malcolm Rozé
 * @see    NeutralUniqueConstraints
 * @since  0.9.0
 */
public final class NeutralIndexes {

    private NeutralIndexes() {

        // Not instantiable
    }

    /**
     * Resolves every index the entity declares.
     *
     * <p>
     * Including the unique ones, which were previously filtered out here and reached
     * nothing else — so {@code @Index(unique = true)} was accepted and silently
     * dropped. A unique index is not interchangeable with a {@code UNIQUE} table
     * constraint either: only an index can carry a row predicate, and "unique among
     * the shared rows, and unique per owner" needs exactly that.
     * </p>
     *
     * @param  type        the annotated entity type.
     * @param  environment the processing environment used for diagnostics.
     * @param  extensions  the registered persistence extensions, consulted for a
     *                     backend's own business-key annotation.
     * @return             the indexes, empty when the entity declares none.
     */
    public static List<PersistenceConfig.IndexDefinition> resolve(
        final SourceType type, final SourceEnvironment environment, final EntityGenerationExtensions extensions) {

        final BusinessKeyConfig businessKey = BusinessKeyConfigResolver.resolve(type, extensions);
        final SchemaConfig schema = SchemaConfigResolver.resolve(type, environment, businessKey);
        final List<PersistenceConfig.IndexDefinition> resolved = new ArrayList<>(schema.indexes().size());

        for (final SchemaConfig.IndexDefinition index: schema.indexes()) {

            resolved.add(
                new PersistenceConfig.IndexDefinition(index.name(), index.columns(), index.unique(), index.where()));
        }
        return List.copyOf(resolved);
    }
}
