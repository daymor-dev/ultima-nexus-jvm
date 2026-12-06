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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.event.EventOperation;
import dev.daymor.ultimanexus.jvm.processor.common.event.EventsConfig;

/**
 * Which single-row writes of a reactive entity's service publish an event.
 *
 * <p>
 * A write publishes when the entity asks for that kind of event and exposes the write. A patch is an update:
 * the history trail and every subscriber to the updated event must see it, whether it arrived as a single-row
 * patch, as an item of a bulk patch or as one row of a filtered patch.
 * </p>
 *
 * {@snippet :
 *
 * boolean publishes = ReactiveEventSurface.patchPublishes(events, operations);
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveServiceEventWeave
 * @since  0.9.0
 */
final class ReactiveEventSurface {

    private ReactiveEventSurface() {

        // Not instantiable
    }

    static boolean savePublishes(final EventsConfig events, final CrudOperationSet ops) {

        return events.publishes(EventOperation.CREATED) && ops.hasSave();
    }

    static boolean updatePublishes(final EventsConfig events, final CrudOperationSet ops) {

        return events.publishes(EventOperation.UPDATED) && ops.hasUpdateById();
    }

    static boolean patchPublishes(final EventsConfig events, final CrudOperationSet ops) {

        return events.publishes(EventOperation.UPDATED) && ops.hasPatchById();
    }

    static boolean deletePublishes(final EventsConfig events, final CrudOperationSet ops) {

        return events.publishes(EventOperation.DELETED) && ops.hasDeleteById();
    }

    static boolean hasFindByIdSurface(final CrudOperationSet ops) {

        return ops.hasFindById() || ops.hasPatchById();
    }
}
