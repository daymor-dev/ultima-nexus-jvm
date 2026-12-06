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

/**
 * Which entity instance an event concerns.
 *
 * <p>
 * The type and the identifier only mean something together — an identifier
 * without its type does not name a row — so they travel as one value rather
 * than as two strings a caller could pass in the wrong order.
 * </p>
 *
 * {@snippet :
 *
 * EntityRef entity = EntityRef.of("Order", orderId.toString());
 * }
 *
 * @param  type the entity type the event concerns.
 * @param  id   the identifier of the entity instance.
 * @author      Malcolm Rozé
 * @see         WebhookEvent
 * @since       0.9.0
 */
public record EntityRef(String type, String id) {

    /**
     * Canonical constructor enforcing the required components.
     *
     * @param type the entity type.
     * @param id   the entity identifier.
     */
    public EntityRef {

        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(id, "id");

        if (type.isBlank()) {

            throw new IllegalArgumentException("type must not be blank");
        }
    }

    /**
     * Creates a reference to one entity instance.
     *
     * @param  type the entity type.
     * @param  id   the entity identifier.
     * @return      the reference.
     */
    public static EntityRef of(final String type, final String id) {

        return new EntityRef(type, id);
    }
}
