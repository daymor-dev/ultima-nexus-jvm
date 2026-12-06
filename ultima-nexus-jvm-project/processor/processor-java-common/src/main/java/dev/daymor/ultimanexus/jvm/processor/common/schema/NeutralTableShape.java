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

import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationExtensions;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Resolves everything a table declares beyond its columns, in one call.
 *
 * <p>
 * The unique constraints, the indexes and the check constraints are read from
 * the same annotations by the same resolver, and all exist for the same reason: they used to be read
 * only where the JPA entity was emitted, so an application that migrates with
 * Flyway got the declaration without the constraint, and a reactive application —
 * which has no JPA entity at all — got nothing. Resolving them together keeps a
 * caller from remembering to ask twice.
 * </p>
 *
 * {@snippet :
 *
 * PersistenceConfig shaped = SourcePersistenceConfigReader.read(source)
 *     .withTableShape(NeutralTableShape.resolve(source, environment, extensions));
 * }
 *
 * @author Malcolm Rozé
 * @see    NeutralUniqueConstraints
 * @see    NeutralIndexes
 * @see    NeutralChecks
 * @since  0.9.0
 */
public final class NeutralTableShape {

    private NeutralTableShape() {

        // Not instantiable
    }

    /**
     * Resolves the table's unique constraints and its indexes.
     *
     * @param  type        the annotated entity type.
     * @param  environment the processing environment used for diagnostics.
     * @param  extensions  the registered persistence extensions.
     * @return             the shape, empty when the entity declares neither.
     */
    public static PersistenceConfig.TableShape resolve(
        final SourceType type, final SourceEnvironment environment, final EntityGenerationExtensions extensions) {

        return new PersistenceConfig.TableShape(NeutralUniqueConstraints.resolve(type, environment, extensions),
            NeutralIndexes.resolve(type, environment, extensions),
            NeutralChecks.resolve(type, environment, extensions));
    }
}
