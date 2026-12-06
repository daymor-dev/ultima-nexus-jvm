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

package dev.daymor.ultimanexus.jvm.processor.java.spring.event;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;

/**
 * Decides whether an entity's output adapter already publishes each lifecycle
 * event, so the service must not publish it again.
 *
 * <p>
 * A store-free messaging output adapter <em>is</em> the write: it publishes the
 * matching {@code Created} / {@code Updated} / {@code Deleted} event itself. A
 * service-level {@code @Events} publish on top would deliver every change twice
 * to each consumer.
 * </p>
 *
 * {@snippet :
 *
 * if (!RelayedEventOutput.publishesEachWrite(metadata)) {
 *
 *     // weave the service-level event publish
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    ServiceEventWeave
 * @since  0.9.0
 */
final class RelayedEventOutput {

    private RelayedEventOutput() {

        // Not instantiable
    }

    /**
     * Returns whether the entity's output adapter publishes each lifecycle event
     * itself — a messaging producer with no relational store.
     *
     * {@snippet :
     *
     * boolean relayed = RelayedEventOutput.publishesEachWrite(metadata);
     * }
     *
     * @param  metadata the entity metadata
     * @return          {@code true} when the output adapter publishes each write
     */
    static boolean publishesEachWrite(final EntityMetadata metadata) {

        final AdapterPlan plan = metadata.adapterPlan();
        return plan.hasMessagingOutput() && !plan.hasRelationalStore();
    }
}
