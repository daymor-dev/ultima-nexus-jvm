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

import org.jspecify.annotations.Nullable;

/**
 * The request of a lookup by business key over messaging: the one read a broker carries as request and reply.
 *
 * <p>
 * Every other inbound message is a fire-and-forget command. A read has to answer, so the lookup is a pair: this request
 * and a {@link LookupReply}. {@link #payload()} is a JSON object naming the key properties in the same shape a save
 * message carries them, for example {@code {"reference":"R-1"}} or, for a compound key,
 * {@code {"region":"EU","serial":7}}; every other property is ignored. {@link #tenant()} is the tenant the read runs
 * under, as on a command.
 * </p>
 *
 * {@snippet :
 *
 * LookupRequest request = new LookupRequest("CourierEntity", "{\"reference\":\"CR-1\"}", null);
 * }
 *
 * @param  entityType the entity's canonical name, as the commands carry it.
 * @param  payload    the JSON object naming the key properties.
 * @param  tenant     the tenant the read runs under, or {@code null} when none is active.
 * @author            Malcolm Rozé
 * @see               LookupReply
 * @since             0.9.0
 */
public record LookupRequest(String entityType, String payload, @Nullable String tenant) {

    /**
     * Canonical constructor rejecting what a lookup cannot do without.
     *
     * @param entityType the entity's canonical name.
     * @param payload    the JSON object naming the key properties.
     * @param tenant     the tenant, or {@code null}.
     */
    public LookupRequest {

        Objects.requireNonNull(entityType, "entityType");
        Objects.requireNonNull(payload, "payload");
    }
}
