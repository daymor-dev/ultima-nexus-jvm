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

import java.util.List;
import java.util.Optional;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Reads the CRUD surface an entity's generated stack exposes, from a
 * language-neutral type.
 *
 * <p>
 * The operations a user requests are not always the operations the stack emits,
 * and the narrowing rules must be applied identically by the processor that
 * generates the application and the one that generates its tests — which is what
 * keeps a generated suite a faithful mirror rather than an independent guess.
 * </p>
 *
 * {@snippet :
 *
 * CrudOperationSet surface = SourceCrudSurfaceReader.read(type, STACK_FQN, adapterPlan, persistenceConfig);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class SourceCrudSurfaceReader {

    /** The annotation attribute naming the requested operations. */
    private static final String OPERATIONS_ATTR = "operations";

    private SourceCrudSurfaceReader() {

        // Not instantiable
    }

    /**
     * Reads the operations the entity's generated stack exposes.
     *
     * @param  type              the annotated entity type
     * @param  annotationFqn     the stack annotation carrying the
     *                           {@code operations} attribute
     * @param  adapterPlan       the entity's resolved adapter plan
     * @param  persistenceConfig the entity's resolved persistence config
     * @return                   the surface the generated stack exposes
     */
    public static CrudOperationSet read(
        final SourceType type, final String annotationFqn, final AdapterPlan adapterPlan,
        final PersistenceConfig persistenceConfig) {

        return resolve(requested(type, annotationFqn), adapterPlan, persistenceConfig);
    }

    /**
     * Narrows an already-requested surface against the entity's adapter plan and
     * persistence config.
     *
     * <p>
     * Kept separate from {@link #read} because the test generator resolves the
     * requested set once and narrows it for several emitted suites.
     * </p>
     *
     * {@snippet :
     *
     * CrudOperationSet surface = SourceCrudSurfaceReader.resolve(requested, adapterPlan, persistenceConfig);
     * }
     *
     * @param  requested         the operations the annotation requested
     * @param  adapterPlan       the entity's resolved adapter plan
     * @param  persistenceConfig the entity's resolved persistence config
     * @return                   the narrowed surface
     */
    public static CrudOperationSet resolve(
        final CrudOperationSet requested, final AdapterPlan adapterPlan, final PersistenceConfig persistenceConfig) {

        final CrudOperationSet stored = restrictForStoreFreeOutput(requested, adapterPlan);

        if (persistenceConfig.immutable()) {

            return stored.withoutWriteOps();
        }
        return stored;
    }

    private static
        CrudOperationSet restrictForStoreFreeOutput(final CrudOperationSet operations, final AdapterPlan adapterPlan) {

        if (!adapterPlan.hasRelationalStore() && adapterPlan.hasStoreFreeOutput()) {

            return operations.writeOpsOnly();
        }
        return operations;
    }

    /**
     * Reads the operations the annotation requested, before any narrowing.
     *
     * @param  type          the annotated entity type
     * @param  annotationFqn the stack annotation's fully qualified name
     * @return               the requested operations, or every operation when
     *                       the attribute was not written
     */
    public static CrudOperationSet requested(final SourceType type, final String annotationFqn) {

        final List<String> written = type.annotation(annotationFqn)
            .map(annotation -> annotation.enumArrayValue(OPERATIONS_ATTR))
            .orElseGet(List::of);

        if (written.isEmpty()) {

            return CrudOperationSet.all();
        }
        return CrudOperationSet.of(written.toArray(String[]::new));
    }

    /**
     * Reports whether an immutable entity requested write operations
     * explicitly, so the caller can warn that they were filtered.
     *
     * @param  type              the annotated entity type
     * @param  annotationFqn     the stack annotation's fully qualified name
     * @param  requested         the operations the annotation requested
     * @param  persistenceConfig the entity's resolved persistence config
     * @return                   {@code true} when a warning is warranted
     */
    public static boolean warnsOnFilteredWrites(
        final SourceType type, final String annotationFqn, final CrudOperationSet requested,
        final PersistenceConfig persistenceConfig) {

        final Optional<SourceAnnotation> annotation = type.annotation(annotationFqn);

        return persistenceConfig.immutable()
            && requested.hasAnyWriteOp()
            && annotation.filter(written -> written.hasAttribute(OPERATIONS_ATTR)).isPresent();
    }
}
