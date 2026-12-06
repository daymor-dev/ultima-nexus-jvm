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

import java.util.Objects;

/**
 * The reply to a {@link LookupRequest}: the row, or the statement that no row the reader may see holds the key.
 *
 * <p>
 * {@link #payload()} is the row serialized by the application's serializer, in the shape a save message accepts, when
 * the outcome is {@link Outcome#FOUND}, and empty otherwise. A row of another owner, another tenant or a soft-deleted
 * one is {@link Outcome#NOT_FOUND} exactly as an absent key is, so the reply never confirms that a hidden row exists.
 * </p>
 *
 * {@snippet :
 *
 * LookupReply found = LookupReply.found("CourierEntity", "{\"id\":\"...\",\"reference\":\"CR-1\"}");
 *
 * LookupReply absent = LookupReply.notFound("CourierEntity");
 * }
 *
 * @param  outcome    whether a row was found.
 * @param  entityType the entity's canonical name.
 * @param  payload    the serialized row, empty when none was found.
 * @author            Malcolm Rozé
 * @see               LookupRequest
 * @since             0.9.0
 */
public record LookupReply(Outcome outcome, String entityType, String payload) {

    /**
     * Canonical constructor rejecting null components.
     *
     * @param outcome    whether a row was found.
     * @param entityType the entity's canonical name.
     * @param payload    the serialized row, empty when none was found.
     */
    public LookupReply {

        Objects.requireNonNull(outcome, "outcome");
        Objects.requireNonNull(entityType, "entityType");
        Objects.requireNonNull(payload, "payload");
    }

    /**
     * Creates the reply of a lookup that found its row.
     *
     * @param  entityType the entity's canonical name.
     * @param  payload    the serialized row.
     * @return            the reply.
     */
    public static LookupReply found(final String entityType, final String payload) {

        return new LookupReply(Outcome.FOUND, entityType, payload);
    }

    /**
     * Creates the reply of a lookup that found no row the reader may see.
     *
     * @param  entityType the entity's canonical name.
     * @return            the reply.
     */
    public static LookupReply notFound(final String entityType) {

        return new LookupReply(Outcome.NOT_FOUND, entityType, "");
    }

    /**
     * What a lookup found.
     */
    public enum Outcome {

        /** A row the reader may see holds the key. */
        FOUND,

        /** No row the reader may see holds the key. */
        NOT_FOUND
    }
}
