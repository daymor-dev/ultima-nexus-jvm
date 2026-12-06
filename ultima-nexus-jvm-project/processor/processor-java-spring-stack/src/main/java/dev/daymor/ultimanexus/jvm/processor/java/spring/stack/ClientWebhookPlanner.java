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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import java.util.List;

import com.squareup.javapoet.ClassName;

import dev.daymor.ultimanexus.jvm.processor.common.client.ClientOperationDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.client.ClientOperationKind;
import dev.daymor.ultimanexus.jvm.processor.common.client.ClientParameter;
import dev.daymor.ultimanexus.jvm.processor.common.client.ClientPathBase;
import dev.daymor.ultimanexus.jvm.processor.common.webhook.WebhookSubscribableConfig;

/**
 * Plans the typed-client methods managing an entity's webhook subscriptions.
 *
 * <p>
 * A consumer that already uses the generated client should not have to hand-
 * write HTTP calls just to subscribe, so the registry's operations are
 * offered as methods like every other endpoint.
 * </p>
 *
 * <p>
 * Registration is planned only when the entity offers self-service. An
 * application that provisions subscriptions itself still gets the read and
 * replay methods, because inspecting deliveries stays useful even when a
 * consumer cannot create the endpoint.
 * </p>
 *
 * {@snippet :
 *
 * ClientWebhookPlanner.plan(operations, config);
 * }
 *
 * @author Malcolm Rozé
 * @see    WebhookSubscribableConfig
 * @since  0.9.0
 */
final class ClientWebhookPlanner {

    /** The HTTP method a read uses. */
    private static final String GET = "GET";

    /** The HTTP method a write uses. */
    private static final String POST = "POST";

    /** The HTTP method a revocation uses. */
    private static final String DELETE = "DELETE";

    /** The path parameter naming one subscription. */
    private static final String SUBSCRIPTION_ID = "subscriptionId";

    /** The path parameter naming one delivery. */
    private static final String DELIVERY_ID = "deliveryId";

    /** The path the registry is served at. */
    private static final String SUBSCRIPTIONS_PATH = "/webhooks/subscriptions";

    /** The path one subscription is addressed at. */
    private static final String SUBSCRIPTION_PATH = "/webhooks/subscriptions/{subscriptionId}";

    /** The path a subscription's deliveries are listed at. */
    private static final String DELIVERIES_PATH = "/webhooks/subscriptions/{subscriptionId}/deliveries";

    /** The path a secret is rotated at. */
    private static final String ROTATE_PATH = "/webhooks/subscriptions/{subscriptionId}/rotate-secret";

    /** The path a failed delivery is replayed at. */
    private static final String REPLAY_PATH = "/webhooks/deliveries/{deliveryId}/replay";

    private ClientWebhookPlanner() {

        // Not instantiable
    }

    /**
     * Appends the webhook-registry operations to the client plan.
     *
     * @param operations the operations the client is generated from.
     * @param config     what the entity offers as managed webhooks.
     */
    static void plan(final List<ClientOperationDescriptor> operations, final WebhookSubscribableConfig config) {

        if (!config.enabled()) {

            return;
        }
        final ClientParameter subscriptionId
            = new ClientParameter(SUBSCRIPTION_ID, ClassName.get(String.class), SUBSCRIPTION_ID);
        final ClientParameter deliveryId = new ClientParameter(DELIVERY_ID, ClassName.get(String.class), DELIVERY_ID);

        if (config.selfService()) {

            operations.add(new ClientOperationDescriptor("registerWebhookSubscription", POST, SUBSCRIPTIONS_PATH,
                List.of(), List.of(), ClientClassNames.SUBSCRIPTION_REQUEST, ClientClassNames.WEBHOOK_REGISTRATION,
                null, ClientOperationKind.EXCHANGE, ClientPathBase.ENTITY));
            operations.add(new ClientOperationDescriptor("deleteWebhookSubscription", DELETE, SUBSCRIPTION_PATH,
                List.of(subscriptionId), List.of(), null, null, null, ClientOperationKind.EXCHANGE,
                ClientPathBase.ENTITY));
            operations.add(new ClientOperationDescriptor("rotateWebhookSecret", POST, ROTATE_PATH,
                List.of(subscriptionId), List.of(), null, ClientClassNames.WEBHOOK_SECRET, null,
                ClientOperationKind.EXCHANGE, ClientPathBase.ENTITY));
        }
        operations.add(new ClientOperationDescriptor("listWebhookSubscriptions", GET, SUBSCRIPTIONS_PATH, List.of(),
            List.of(), null, ClientClassNames.LIST, ClientClassNames.WEBHOOK_SUBSCRIPTION, ClientOperationKind.EXCHANGE,
            ClientPathBase.ENTITY));
        operations.add(new ClientOperationDescriptor("findWebhookSubscription", GET, SUBSCRIPTION_PATH,
            List.of(subscriptionId), List.of(), null, ClientClassNames.WEBHOOK_SUBSCRIPTION, null,
            ClientOperationKind.EXCHANGE, ClientPathBase.ENTITY));
        operations.add(new ClientOperationDescriptor("listWebhookDeliveries", GET, DELIVERIES_PATH,
            List.of(subscriptionId), List.of(), null, ClientClassNames.LIST, ClientClassNames.WEBHOOK_DELIVERY,
            ClientOperationKind.EXCHANGE, ClientPathBase.ENTITY));
        operations.add(
            new ClientOperationDescriptor("replayWebhookDelivery", POST, REPLAY_PATH, List.of(deliveryId), List.of(),
                null, ClientClassNames.WEBHOOK_DELIVERY, null, ClientOperationKind.EXCHANGE, ClientPathBase.ENTITY));
    }
}
