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

import java.util.List;

/**
 * What a subscription-management view reads and acts through.
 *
 * <p>
 * A tenant administrator manages their own webhooks here: they see which
 * endpoints are registered, how deliveries to each have gone, and can replay
 * one that failed once the endpoint is fixed. That last action is the reason
 * the view is worth having — a failed delivery is otherwise a dead end.
 * </p>
 *
 * <p>
 * The accessor is transport-neutral. A mono-repo application binds it to the
 * ports directly; a multi-repo one binds it to the typed client. The view
 * renders the same either way.
 * </p>
 *
 * {@snippet :
 *
 * List<WebhookSubscriptionView> endpoints = accessor.findSubscriptions();
 *
 * List<WebhookDeliveryView> attempts = accessor.findDeliveries(endpoints.getFirst().id());
 * }
 *
 * @author Malcolm Rozé
 * @see    WebhookSubscriptionView
 * @since  0.9.0
 */
public interface FrontendWebhookAccessor {

    /**
     * Returns the endpoints the current tenant has registered.
     *
     * @return the registered subscriptions, never {@code null}.
     */
    List<WebhookSubscriptionView> findSubscriptions();

    /**
     * Returns how one subscription's deliveries have gone.
     *
     * @param  subscriptionId the subscription identifier.
     * @return                the deliveries, most recent first.
     */
    List<WebhookDeliveryView> findDeliveries(String subscriptionId);

    /**
     * Makes a failed delivery due again.
     *
     * @param  deliveryId the delivery identifier.
     * @return            {@code true} when the delivery was requeued.
     */
    boolean replayDelivery(String deliveryId);
}
