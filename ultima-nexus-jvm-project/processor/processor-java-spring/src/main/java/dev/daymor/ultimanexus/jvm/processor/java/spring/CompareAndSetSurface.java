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

package dev.daymor.ultimanexus.jvm.processor.java.spring;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.internal.Internal;
import dev.daymor.ultimanexus.jvm.processor.java.spring.sideeffect.ServiceSideEffectWeave;

/**
 * Decides whether an entity's blocking stack offers the compare-and-set write,
 * {@code updateByIdIf}, and names the method every generator emits for it.
 *
 * <p>
 * The write needs a store that can decide a condition together with the write:
 * the JPA, Spring Data JDBC and jOOQ adapters can, so an entity they store gets
 * it whenever it can be updated at all. The generators for the output port,
 * the persistence adapter, the service and its weaves all ask this one rule, so
 * a port the adapter implements is always a port the service exposes, and the
 * reverse. The write is not offered where it could not keep its promise:
 * </p>
 * <ul>
 * <li>a store-free entity — an HTTP client, a message producer, an AI model or a
 * notification — has no stored row to compare against;</li>
 * <li>an entity whose adapter or service extends a hand-written base type
 * declares its own port surface, which the generated write cannot assume;</li>
 * <li>an entity with a store-keeping side-effect runs that side-effect around
 * the plain replacement only, so a compare-and-set write would skip it.</li>
 * </ul>
 *
 * <p>
 * The reactive stack decides the same question for its R2DBC adapter on its
 * own.
 * </p>
 *
 * {@snippet :
 *
 * if (CompareAndSetSurface.offeredBy(metadata)) {
 *
 *     builder.addMethod(compareAndSetMethod());
 * }
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Internal
public final class CompareAndSetSurface {

    /** The name of the compare-and-set write on every port and service. */
    public static final String METHOD = "updateByIdIf";

    /** The name of the write that sets only the named fields, on every port and service. */
    public static final String FIELDS_METHOD = "updateFieldsByIdIf";

    /** The name of the field-selection parameter every generated signature carries. */
    public static final String FIELDS_PARAM = "fields";

    /** The name of the condition parameter every generated signature carries. */
    public static final String EXPECTED_PARAM = "expected";

    private CompareAndSetSurface() {

        // Not instantiable
    }

    /**
     * Returns whether the persistence layer (output port and store adapter) carries
     * {@code updateByIdIf}.
     *
     * <p>
     * The same conditions as {@link #offeredBy}, judged on the persistence-layer
     * operations: a state-machine entity persists through {@code UPDATE_BY_ID} even
     * when it declares no update route, and its transitions write through
     * {@code updateByIdIf} so the stored state is part of the condition. Service
     * side effects only concern the service surface, so they do not count here.
     * </p>
     *
     * @param  metadata the entity metadata.
     * @return          {@code true} when the output port and adapter carry the conditional write.
     */
    public static boolean persistsConditionally(final EntityMetadata metadata) {

        final AdapterPlan plan = metadata.adapterPlan();

        return metadata.persistenceOperations().hasUpdateById()
            && !plan.hasStoreFreeOutput()
            && !plan.hasR2dbcOutput()
            && !metadata.hasBaseType();
    }

    /**
     * Returns whether the entity's blocking stack offers the compare-and-set
     * write.
     *
     * @param  metadata the entity metadata.
     * @return          {@code true} when the entity can be updated and its
     *                  relational store decides the write.
     */
    public static boolean offeredBy(final EntityMetadata metadata) {

        final AdapterPlan plan = metadata.adapterPlan();

        return metadata.operations().hasUpdateById()
            && !plan.hasStoreFreeOutput()
            && !plan.hasR2dbcOutput()
            && !metadata.hasBaseType()
            && !ServiceSideEffectWeave.isPresent(metadata);
    }
}
