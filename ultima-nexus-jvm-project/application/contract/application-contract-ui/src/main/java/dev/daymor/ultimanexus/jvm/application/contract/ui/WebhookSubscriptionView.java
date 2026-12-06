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

package dev.daymor.ultimanexus.jvm.application.contract.ui;

import java.util.Objects;

/**
 * One registered endpoint as a management view renders it.
 *
 * <p>
 * Deliberately does not carry the signing secret. The view is a management
 * surface rather than a way to recover a lost credential, and a secret that
 * can be re-read on a page is one a shoulder-surfer or a cached screenshot
 * can steal — a consumer who loses theirs rotates it instead.
 * </p>
 *
 * {@snippet :
 *
 * WebhookSubscriptionView view = new WebhookSubscriptionView("sub_1", "https://consumer.example.com/hooks",
 *     "Order.CREATED", true, "Order feed");
 * }
 *
 * @param  id          the subscription's identifier.
 * @param  endpoint    the URL deliveries are POSTed to.
 * @param  eventTypes  the wanted event types, rendered as one line.
 * @param  active      whether deliveries are currently sent.
 * @param  description the consumer's own label, or an empty string.
 * @author             Malcolm Rozé
 * @see                FrontendWebhookAccessor
 * @since              0.9.0
 */
public record WebhookSubscriptionView(
    String id, String endpoint, String eventTypes, boolean active, String description) {

    /**
     * Canonical constructor enforcing the required components.
     *
     * @param id          the subscription identifier.
     * @param endpoint    the delivery URL.
     * @param eventTypes  the wanted event types.
     * @param active      whether deliveries are sent.
     * @param description the consumer's label.
     */
    public WebhookSubscriptionView {

        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(endpoint, "endpoint");
        Objects.requireNonNull(eventTypes, "eventTypes");
        Objects.requireNonNull(description, "description");
    }
}
