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

package dev.daymor.ultimanexus.jvm.processor.common.webhook;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * What one entity offers external consumers as managed webhooks.
 *
 * <p>
 * This is the resolved form of the annotation the generators emit from: which
 * event types are on offer, where the subscription registry is served, and
 * whether consumers may register endpoints themselves.
 * </p>
 *
 * {@snippet :
 *
 * WebhookSubscribableConfig config = WebhookSubscribableConfigReader.resolve(typeElement, messager);
 *
 * if (config.enabled()) {
 *
 *     emitSubscriptionRegistry(config);
 * }
 * }
 *
 * @param  enabled     whether the entity is offered as managed webhooks.
 * @param  eventTypes  the offered event types; empty means every type the
 *                     entity publishes.
 * @param  path        the registry path, or empty to serve it under the
 *                     entity's own path.
 * @param  selfService whether consumers may register endpoints over the API.
 * @author             Malcolm Rozé
 * @see                WebhookSubscribableConfigReader
 * @since              0.9.0
 */
public record WebhookSubscribableConfig(boolean enabled, List<String> eventTypes, String path, boolean selfService) {

    /**
     * Canonical constructor enforcing the required components and copying the
     * offered types in their declared order.
     *
     * @param enabled     whether webhooks are offered.
     * @param eventTypes  the offered event types.
     * @param path        the registry path.
     * @param selfService whether consumers may self-register.
     */
    public WebhookSubscribableConfig {

        Objects.requireNonNull(eventTypes, "eventTypes");
        Objects.requireNonNull(path, "path");

        // Declaration order is what the generated registry documents and what a consumer sees offered, so it must
        // survive the copy.
        eventTypes = Collections.unmodifiableList(new ArrayList<>(eventTypes));
    }

    /**
     * Returns the configuration of an entity offering no webhooks.
     *
     * @return the disabled configuration.
     */
    public static WebhookSubscribableConfig disabled() {

        return new WebhookSubscribableConfig(false, List.of(), "", true);
    }

    /**
     * Returns whether the entity narrows what consumers may subscribe to.
     *
     * @return {@code true} when only named event types are offered.
     */
    public boolean narrowsEventTypes() {

        return !eventTypes.isEmpty();
    }
}
