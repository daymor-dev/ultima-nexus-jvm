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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webhook;

import java.util.Objects;
import java.util.Set;

/**
 * The entity types an application offers as managed webhooks.
 *
 * <p>
 * The set is fixed at compile time from the entities declared
 * subscribable, and published as a bean so each stack's configuration wires
 * the event bridge that suits it: the blocking bridge on a servlet
 * application, the non-blocking one on a reactive application. An event from
 * an entity outside the set is never offered to a subscriber, so adding an
 * internal event cannot silently widen what external systems receive.
 * </p>
 *
 * {@snippet :
 *
 * WebhookSubscribableTypes types = new WebhookSubscribableTypes(Set.of("Order", "Invoice"));
 *
 * boolean offered = types.contains("Order");
 * }
 *
 * @param  names the simple names of the entity types offered as webhooks.
 * @author       Malcolm Rozé
 * @see          WebhookEventTranslator
 * @since        0.9.0
 */
public record WebhookSubscribableTypes(Set<String> names) {

    /**
     * Creates the set of subscribable entity types.
     *
     * @param names the simple names of the entity types offered as webhooks.
     */
    public WebhookSubscribableTypes {

        names = Set.copyOf(Objects.requireNonNull(names, "names"));
    }

    /**
     * Tells whether the given entity type is offered as webhooks.
     *
     * {@snippet :
     *
     * if (types.contains("Order")) {
     *
     *     pipeline.fanOut(event);
     * }
     * }
     *
     * @param  entityType the simple name of the entity type.
     * @return            {@code true} when subscribers may receive its events.
     */
    public boolean contains(final String entityType) {

        return names.contains(entityType);
    }
}
