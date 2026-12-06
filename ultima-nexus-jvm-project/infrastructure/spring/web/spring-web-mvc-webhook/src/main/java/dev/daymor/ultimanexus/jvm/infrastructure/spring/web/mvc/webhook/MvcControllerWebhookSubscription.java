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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.webhook;

import java.net.URI;
import java.util.List;

import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.server.ResponseStatusException;

import dev.daymor.ultimanexus.jvm.application.contract.webhook.SubscriptionRequest;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookDelivery;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookDeliveryPort;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookEndpointPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookEndpointRejectedException;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookRegistration;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookSecret;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookSubscription;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookSubscriptionPort;

/**
 * The self-service registry external consumers manage their webhooks through.
 *
 * <p>
 * A consumer registers a URL, lists what they have registered, inspects how
 * deliveries have gone, replays one that failed, rotates a secret they have
 * lost, and revokes a subscription they no longer want. Every operation is
 * scoped to the caller's tenant, so one consumer can neither see nor act on
 * another's endpoints.
 * </p>
 *
 * <p>
 * Registration answers {@code 201 Created} with the signing secret in the
 * body, and a rotation answers with the fresh one. No other response ever
 * carries it — a consumer who loses it rotates rather than re-reads,
 * because a secret that can be retrieved is one an attacker with read
 * access can steal.
 * </p>
 *
 * {@snippet :
 *
 * @RestController
 * @RequestMapping("/api/orders")
 * public class OrderWebhookController implements MvcControllerWebhookSubscription {
 *
 *     // getters supplying the ports
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    WebhookSubscriptionPort
 * @since  0.9.0
 */
public interface MvcControllerWebhookSubscription {

    /**
     * Registers a new endpoint and returns its one-time signing secret.
     *
     * @param  request the endpoint, wanted event types and optional label.
     * @return         the created subscription and its secret.
     */
    @PostMapping("/webhooks/subscriptions")
    default ResponseEntity<WebhookRegistration> registerSubscription(@RequestBody final SubscriptionRequest request) {

        final URI endpoint = request.requiredEndpoint();

        try {

            getWebhookEndpointPolicy().requireAcceptable(endpoint);
        } catch (final WebhookEndpointRejectedException refused) {

            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, refused.getMessage(), refused);
        }
        final WebhookRegistration registration = getWebhookSubscriptionPort().register(endpoint,
            request.resolvedEventTypes(), tenantOrNull(), request.description());
        return ResponseEntity.status(HttpStatus.CREATED).body(registration);
    }

    /**
     * Lists the endpoints the calling tenant has registered.
     *
     * @return the tenant's subscriptions.
     */
    @GetMapping("/webhooks/subscriptions")
    default ResponseEntity<List<WebhookSubscription>> listSubscriptions() {

        return ResponseEntity.ok(getWebhookSubscriptionPort().findAll(tenantOrNull()));
    }

    /**
     * Returns one endpoint the calling tenant owns.
     *
     * @param  subscriptionId the subscription identifier.
     * @return                the subscription, or {@code 404} when it does
     *                        not exist or belongs to another tenant.
     */
    @GetMapping("/webhooks/subscriptions/{subscriptionId}")
    default ResponseEntity<WebhookSubscription> findSubscription(@PathVariable final String subscriptionId) {

        return getWebhookSubscriptionPort().find(subscriptionId, tenantOrNull())
            .map(ResponseEntity::ok)
            .orElseGet(() -> ResponseEntity.notFound().build());
    }

    /**
     * Replaces a subscription's signing secret with a fresh one.
     *
     * @param  subscriptionId the subscription identifier.
     * @return                the new secret, or {@code 404} when the
     *                        subscription is not the tenant's.
     */
    @PostMapping("/webhooks/subscriptions/{subscriptionId}/rotate-secret")
    default ResponseEntity<WebhookSecret> rotateSecret(@PathVariable final String subscriptionId) {

        return getWebhookSubscriptionPort().rotateSecret(subscriptionId, tenantOrNull())
            .map(secret -> ResponseEntity.ok(new WebhookSecret(secret)))
            .orElseGet(() -> ResponseEntity.notFound().build());
    }

    /**
     * Revokes a subscription, ending its deliveries.
     *
     * @param  subscriptionId the subscription identifier.
     * @return                {@code 204} when removed, {@code 404} when the
     *                        subscription is not the tenant's.
     */
    @DeleteMapping("/webhooks/subscriptions/{subscriptionId}")
    default ResponseEntity<Void> deleteSubscription(@PathVariable final String subscriptionId) {

        if (getWebhookSubscriptionPort().delete(subscriptionId, tenantOrNull())) {

            return ResponseEntity.noContent().build();
        }
        return ResponseEntity.notFound().build();
    }

    /**
     * Lists how a subscription's deliveries have gone.
     *
     * @param  subscriptionId the subscription identifier.
     * @return                the deliveries, most recent first.
     */
    @GetMapping("/webhooks/subscriptions/{subscriptionId}/deliveries")
    default ResponseEntity<List<WebhookDelivery>> listDeliveries(@PathVariable final String subscriptionId) {

        return ResponseEntity.ok(getWebhookDeliveryPort().findBySubscription(subscriptionId, tenantOrNull()));
    }

    /**
     * Makes a failed delivery due again.
     *
     * @param  deliveryId the delivery identifier.
     * @return            the requeued delivery, or {@code 404} when it is
     *                    not the tenant's.
     */
    @PostMapping("/webhooks/deliveries/{deliveryId}/replay")
    default ResponseEntity<WebhookDelivery> replayDelivery(@PathVariable final String deliveryId) {

        return getWebhookDeliveryPort().replay(deliveryId, tenantOrNull())
            .map(ResponseEntity::ok)
            .orElseGet(() -> ResponseEntity.notFound().build());
    }

    /**
     * Returns the registry the endpoints are held in.
     *
     * @return the subscription registry.
     */
    WebhookSubscriptionPort getWebhookSubscriptionPort();

    /**
     * Returns the record the deliveries are held in.
     *
     * @return the delivery record.
     */
    WebhookDeliveryPort getWebhookDeliveryPort();

    /**
     * Returns the policy deciding which endpoints a subscription may name.
     *
     * <p>
     * The default is {@link WebhookEndpointPolicy#strict()}: {@code https} only, on public addresses. A
     * generated controller returns the policy bean the application configured with
     * {@code ultima-nexus.webhook.endpoint.*}. A refused endpoint is answered {@code 400}.
     * </p>
     *
     * @return the endpoint policy.
     */
    default WebhookEndpointPolicy getWebhookEndpointPolicy() {

        return WebhookEndpointPolicy.strict();
    }

    /**
     * Returns the tenant the caller belongs to.
     *
     * <p>
     * An application that is not multi-tenant leaves this empty, and every
     * operation then reads and writes the single unscoped registry.
     * </p>
     *
     * @return the calling tenant, or empty in a single-tenant application.
     */
    default String getTenant() {

        return "";
    }

    private @Nullable String tenantOrNull() {

        final String tenant = getTenant();

        if (tenant.isEmpty()) {

            return null;
        }
        return tenant;
    }
}
