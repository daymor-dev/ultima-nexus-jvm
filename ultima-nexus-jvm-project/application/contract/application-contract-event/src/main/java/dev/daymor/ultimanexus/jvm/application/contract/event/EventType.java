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

package dev.daymor.ultimanexus.jvm.application.contract.event;

/**
 * The lifecycle change an {@link EntityEvent} describes.
 *
 * <p>
 * One constant per persistence-mutating operation the framework
 * publishes events for. A consumer can switch on the type to react
 * to a specific change, or treat every type uniformly when it only
 * needs the carried entity snapshot.
 * </p>
 *
 * {@snippet :
 *
 * void onChange(EntityEvent<Company> event) {
 *
 *     switch (event.type()) {
 *
 *         case CREATED -> index(event.entity());
 *         case UPDATED -> reindex(event.entity());
 *         case DELETED -> remove(event.entity());
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    EntityEvent
 * @since  0.9.0
 */
public enum EventType {

    /** A new entity was persisted. */
    CREATED,

    /** An existing entity was modified. */
    UPDATED,

    /** An existing entity was removed. */
    DELETED,

    /** An existing entity changed lifecycle state through a guarded transition. */
    TRANSITIONED
}
