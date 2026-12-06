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

package dev.daymor.ultimanexus.jvm.application.contract.webhook;

import java.util.Objects;

import org.jspecify.annotations.Nullable;

/**
 * What an event carries, and whose data it is.
 *
 * <p>
 * The body and the tenant belong together because the tenant is what decides
 * who may receive the body. Keeping them as one value means a caller cannot
 * pass a payload onward while forgetting the ownership that governs its
 * delivery.
 * </p>
 *
 * {@snippet :
 *
 * EventPayload payload = EventPayload.of(bodyJson, "acme");
 * }
 *
 * @param  body   the serialized JSON body delivered to consumers.
 * @param  tenant the tenant the event was raised in, or {@code null} in a
 *                single-tenant application.
 * @author        Malcolm Rozé
 * @see           WebhookEvent
 * @since         0.9.0
 */
public record EventPayload(String body, @Nullable String tenant) {

    /**
     * Canonical constructor enforcing the required components.
     *
     * @param body   the serialized JSON body.
     * @param tenant the raising tenant, or {@code null}.
     */
    public EventPayload {

        Objects.requireNonNull(body, "body");
    }

    /**
     * Creates a payload for a tenant's event.
     *
     * @param  body   the serialized JSON body.
     * @param  tenant the raising tenant, or {@code null}.
     * @return        the payload.
     */
    public static EventPayload of(final String body, final @Nullable String tenant) {

        return new EventPayload(body, tenant);
    }
}
