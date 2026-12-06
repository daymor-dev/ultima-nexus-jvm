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

import org.jspecify.annotations.Nullable;

/**
 * The transaction boundary at which an entity's published events are
 * delivered, resolved from the {@code @Events.on()} attribute.
 *
 * <p>
 * Vendor-neutral counterpart of the application-layer event-phase
 * enum: the processor resolves the {@code @Events} string value into
 * one of these constants and the generator maps it back to the
 * contract enum when stamping the consumer template. The framework
 * default is {@link #AFTER_COMMIT}.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    EventsConfig
 * @since  0.9.0
 */
public enum EventDeliveryPhase {

    /** Deliver after the write transaction commits — the default. */
    AFTER_COMMIT,

    /** Deliver just before the write transaction commits. */
    BEFORE_COMMIT,

    /** Deliver after the write transaction rolls back. */
    AFTER_ROLLBACK,

    /** Deliver after the write transaction completes, regardless of outcome. */
    AFTER_COMPLETION;

    /**
     * Resolves a phase from its {@code @Events.on()} string value,
     * returning {@code null} when the value matches no constant so the
     * caller can surface a diagnostic.
     *
     * @param  name the raw attribute value.
     * @return      the matching phase, or {@code null} when unknown.
     */
    public static @Nullable EventDeliveryPhase fromName(final String name) {

        for (final EventDeliveryPhase phase: values()) {

            if (phase.name().equals(name)) {

                return phase;
            }
        }
        return null;
    }
}
