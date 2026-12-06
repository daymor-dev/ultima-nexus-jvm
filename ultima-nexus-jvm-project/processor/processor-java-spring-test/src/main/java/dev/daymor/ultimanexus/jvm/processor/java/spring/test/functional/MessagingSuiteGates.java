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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.functional;

import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.event.EventOperation;
import dev.daymor.ultimanexus.jvm.processor.common.event.EventsConfig;

/**
 * The predicates deciding which {@code FTMessaging*} suites a message-driven
 * entity carries.
 *
 * <p>
 * A persisting entity's suites assert each write against the entity's real
 * table, so those gates start from the same store requirement. A store-free
 * entity whose output relays each write as a published event is covered by the
 * relay gates instead, which assert the event. They live here rather than on
 * the emitter so a new suite adds a predicate without widening the emitter past
 * its method budget.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    EntityMessagingFunctionalTestEmitter
 * @since  0.9.0
 */
final class MessagingSuiteGates {

    private MessagingSuiteGates() {

        // Not instantiable
    }

    /**
     * Returns whether the entity's writes land in a table a suite can assert
     * against.
     *
     * <p>
     * A store-free entity — a message-in / message-out processor with no database
     * — is covered by no messaging suite, because there is no row to read back.
     * </p>
     *
     * @param  metadata the entity metadata
     * @return          {@code true} when a messaging suite can assert over a table
     */
    static boolean assertableOverTable(final EntityMetadata metadata) {

        return metadata.adapterPlan().hasMessagingInput() && metadata.adapterPlan().hasRelationalStore();
    }

    /**
     * Returns whether a reactive message-driven entity's writes land in a table a suite can assert against and its
     * save function is carried, so a suite can seed a row.
     *
     * @param  metadata the entity metadata
     * @return          {@code true} when a reactive messaging suite can seed and assert over a table
     */
    static boolean reactiveAssertableOverTable(final EntityMetadata metadata) {

        final AdapterPlan plan = metadata.adapterPlan();
        return plan.hasReactiveMessagingInput() && plan.hasR2dbcOutput() && metadata.operations().exposesSave();
    }

    /**
     * Returns whether the reactive inbound write lifecycle - save, update and delete - is carried over messaging and
     * lands in a table a suite can assert against.
     *
     * <p>
     * The reactive consumers are generated for exactly the operations the entity exposes, so, unlike the blocking
     * gate, no {@code @ExposeMessaging} operation subset narrows them.
     * </p>
     *
     * @param  metadata the entity metadata
     * @return          {@code true} when the reactive write suite applies
     */
    static boolean reactiveWriteLifecycleCarried(final EntityMetadata metadata) {

        return reactiveAssertableOverTable(metadata)
            && metadata.operations().hasUpdateById()
            && metadata.operations().hasDeleteById();
    }

    /**
     * Returns whether the reactive {@code @Events} suite applies - the reactive write lifecycle is carried and the
     * entity publishes a created, an updated and a deleted event, the last of which needs a find-by-id surface to load
     * the removed snapshot.
     *
     * @param  metadata the entity metadata
     * @return          {@code true} when the reactive messaging events suite applies
     */
    static boolean reactiveEventsCarried(final EntityMetadata metadata) {

        final EventsConfig events = metadata.dtoContext().eventsConfig();
        final CrudOperationSet operations = metadata.operations();
        return reactiveWriteLifecycleCarried(metadata)
            && events.publishes(EventOperation.CREATED)
            && events.publishes(EventOperation.UPDATED)
            && events.publishes(EventOperation.DELETED)
            && (operations.hasFindById() || operations.hasPatchById());
    }

    /**
     * Returns whether the entity relays its inbound commands as published events
     * instead of persisting them — a message-driven entity whose only output is a
     * store-free messaging producer.
     *
     * <p>
     * Such an entity is a {@code message in -> service -> event out} processor
     * with no row to read back, so its commands are proven by the event each one
     * is relayed as. A store-free entity whose output is another side effect (an
     * HTTP call, a model, a notification) publishes nothing a suite could observe,
     * and is not covered.
     * </p>
     *
     * @param  metadata the entity metadata
     * @return          {@code true} when a relay suite can assert over the
     *                  published events
     */
    static boolean relaysAsEvents(final EntityMetadata metadata) {

        final AdapterPlan plan = metadata.adapterPlan();
        return plan.hasMessagingInput() && plan.hasMessagingOutput() && !plan.hasRelationalStore();
    }

    /**
     * Returns whether a save command is relayed as a {@code Created} event.
     *
     * @param  metadata the entity metadata
     * @return          {@code true} when the relay save suite applies
     */
    static boolean relaySaveCarried(final EntityMetadata metadata) {

        return relaysAsEvents(metadata) && carries(metadata, CrudOperation.SAVE, metadata.operations().exposesSave());
    }

    /**
     * Returns whether an update command is relayed as an {@code Updated} event.
     *
     * @param  metadata the entity metadata
     * @return          {@code true} when the relay update suite applies
     */
    static boolean relayUpdateCarried(final EntityMetadata metadata) {

        return relaysAsEvents(metadata)
            && carries(metadata, CrudOperation.UPDATE_BY_ID, metadata.operations().hasUpdateById());
    }

    /**
     * Returns whether a delete command is relayed as a {@code Deleted} event.
     *
     * @param  metadata the entity metadata
     * @return          {@code true} when the relay delete suite applies
     */
    static boolean relayDeleteCarried(final EntityMetadata metadata) {

        return relaysAsEvents(metadata)
            && carries(metadata, CrudOperation.DELETE_BY_ID, metadata.operations().hasDeleteById());
    }

    /**
     * Returns whether the inbound write lifecycle — save, update and delete — is
     * carried over messaging.
     *
     * @param  metadata the entity metadata
     * @return          {@code true} when the write suite applies
     */
    static boolean writeLifecycleCarried(final EntityMetadata metadata) {

        return assertableOverTable(metadata)
            && carries(metadata, CrudOperation.SAVE, metadata.operations().exposesSave())
            && carries(metadata, CrudOperation.UPDATE_BY_ID, metadata.operations().hasUpdateById())
            && carries(metadata, CrudOperation.DELETE_BY_ID, metadata.operations().hasDeleteById());
    }

    /**
     * Returns whether the {@code @Events} suite applies — the write lifecycle is
     * carried over messaging and the entity publishes a created, an updated and a
     * deleted event, so the three commands can each be matched to their event.
     *
     * @param  metadata the entity metadata
     * @return          {@code true} when the messaging events suite applies
     */
    static boolean eventsCarried(final EntityMetadata metadata) {

        final EventsConfig events = metadata.dtoContext().eventsConfig();
        return writeLifecycleCarried(metadata)
            && events.publishes(EventOperation.CREATED)
            && events.publishes(EventOperation.UPDATED)
            && events.publishes(EventOperation.DELETED);
    }

    /**
     * Returns whether the soft-delete restore suite applies.
     *
     * @param  metadata the entity metadata
     * @return          {@code true} when the restore suite applies
     */
    static boolean restoreCarried(final EntityMetadata metadata) {

        return assertableOverTable(metadata) && metadata.restorable() && metadata.operations().hasDeleteById();
    }

    /**
     * Returns whether the partial-update suite applies.
     *
     * @param  metadata the entity metadata
     * @return          {@code true} when the patch suite applies
     */
    static boolean patchCarried(final EntityMetadata metadata) {

        return assertableOverTable(metadata)
            && metadata.operations().hasPatchById()
            && metadata.adapterPlan().hasJpaOutput()
            && metadata.adapterPlan().carriesMessagingOperation(CrudOperation.PATCH_BY_ID);
    }

    private static
        boolean carries(final EntityMetadata metadata, final CrudOperation operation, final boolean enabledOnCore) {

        final AdapterPlan plan = metadata.adapterPlan();
        return enabledOnCore && plan.carriesMessagingOperation(operation);
    }
}
