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

package dev.daymor.ultimanexus.jvm.processor.common.event;

/**
 * The lifecycle change an entity publishes a domain event for,
 * resolved from the {@code @Events.publish()} attribute.
 *
 * <p>
 * Vendor-neutral counterpart of the application-layer event type
 * enum: the processor resolves the {@code @Events} string values into
 * these constants and the generator maps each back to the contract
 * enum and the matching write operation it weaves a publish call into.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    EventsConfig
 * @since  0.9.0
 */
public enum EventOperation {

    /** Publish when a new entity is saved (the {@code save} operation). */
    CREATED,

    /** Publish when an existing entity is updated ({@code updateById} / {@code applyPatchById}). */
    UPDATED,

    /** Publish when an entity is removed (the {@code deleteById} operation). */
    DELETED
}
