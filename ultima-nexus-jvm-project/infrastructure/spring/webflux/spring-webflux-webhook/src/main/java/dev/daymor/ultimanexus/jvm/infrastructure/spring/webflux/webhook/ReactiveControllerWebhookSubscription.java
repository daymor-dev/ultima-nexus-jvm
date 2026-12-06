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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.webhook;

import java.net.URI;
import java.util.concurrent.Flow;

import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import dev.daymor.ultimanexus.jvm.application.contract.webhook.ReactiveWebhookDeliveryPort;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.ReactiveWebhookSubscriptionPort;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.SubscriptionRequest;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookDelivery;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookEndpointPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookEndpointRejectedException;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookRegistration;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookSecret;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookSubscription;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * The non-blocking peer of the self-service webhook registry.
 *
 * <p>
 * Exposes the same operations at the same paths as the blocking controller —
 * register, list, inspect deliveries, replay, rotate, revoke — so a consumer
 * integrates against one API regardless of which stack the application runs
 * on. Tenant scoping and the disclose-the-secret-once rule are identical.
 * </p>
 *
 * {@snippet :
 *
 * @RestController
 * @RequestMapping("/api/orders")
 * public class OrderWebhookController implements ReactiveControllerWebhookSubscription {
 *
 *     // getters supplying the ports
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveWebhookSubscriptionPort
 * @since  0.9.0
 */
public interface ReactiveControllerWebhookSubscription {

    /**
     * Registers a new endpoint and returns its one-time signing secret.
     *
     * @param  request the endpoint, wanted event types and optional label.
     * @return         the created subscription and its secret.
     */
    @PostMapping("/webhooks/subscriptions")
    default
        Mono<ResponseEntity<WebhookRegistration>> registerSubscription(@RequestBody final SubscriptionRequest request) {

        final URI endpoint = request.requiredEndpoint();
        // Resolving the host blocks, so the check runs off the event loop.
        return Mono.fromRunnable(() -> getWebhookEndpointPolicy().requireAcceptable(endpoint))
            .subscribeOn(Schedulers.boundedElastic())
            .onErrorMap(WebhookEndpointRejectedException.class,
                refused -> new ResponseStatusException(HttpStatus.BAD_REQUEST, refused.getMessage(), refused))
            .then(Mono.defer(() -> Mono.from(ReactorFlow.toFlux(getReactiveWebhookSubscriptionPort().register(endpoint,
                request.resolvedEventTypes(), tenantOrNull(), request.description())))))
            .map(registration -> ResponseEntity.status(HttpStatus.CREATED).body(registration));
    }

    /**
     * Lists the endpoints the calling tenant has registered.
     *
     * @return the tenant's subscriptions.
     */
    @GetMapping("/webhooks/subscriptions")
    default Flux<WebhookSubscription> listSubscriptions() {

        return flux(getReactiveWebhookSubscriptionPort().findAll(tenantOrNull()));
    }

    /**
     * Returns one endpoint the calling tenant owns.
     *
     * @param  subscriptionId the subscription identifier.
     * @return                the subscription, or {@code 404} when it does
     *                        not exist or belongs to another tenant.
     */
    @GetMapping("/webhooks/subscriptions/{subscriptionId}")
    default Mono<ResponseEntity<WebhookSubscription>> findSubscription(@PathVariable final String subscriptionId) {

        return flux(getReactiveWebhookSubscriptionPort().find(subscriptionId, tenantOrNull())).next()
            .map(ResponseEntity::ok)
            .defaultIfEmpty(ResponseEntity.notFound().build());
    }

    /**
     * Replaces a subscription's signing secret with a fresh one.
     *
     * @param  subscriptionId the subscription identifier.
     * @return                the new secret, or {@code 404} when the
     *                        subscription is not the tenant's.
     */
    @PostMapping("/webhooks/subscriptions/{subscriptionId}/rotate-secret")
    default Mono<ResponseEntity<WebhookSecret>> rotateSecret(@PathVariable final String subscriptionId) {

        return flux(getReactiveWebhookSubscriptionPort().rotateSecret(subscriptionId, tenantOrNull())).next()
            .map(secret -> ResponseEntity.ok(new WebhookSecret(secret)))
            .defaultIfEmpty(ResponseEntity.notFound().build());
    }

    /**
     * Revokes a subscription, ending its deliveries.
     *
     * @param  subscriptionId the subscription identifier.
     * @return                {@code 204} when removed, {@code 404} when the
     *                        subscription is not the tenant's.
     */
    @DeleteMapping("/webhooks/subscriptions/{subscriptionId}")
    default Mono<ResponseEntity<Void>> deleteSubscription(@PathVariable final String subscriptionId) {

        return flux(getReactiveWebhookSubscriptionPort().delete(subscriptionId, tenantOrNull())).next()
            .map(ReactiveControllerWebhookSubscription::removalResponse)
            .defaultIfEmpty(ResponseEntity.notFound().build());
    }

    /**
     * Lists how a subscription's deliveries have gone.
     *
     * @param  subscriptionId the subscription identifier.
     * @return                the deliveries, most recent first.
     */
    @GetMapping("/webhooks/subscriptions/{subscriptionId}/deliveries")
    default Flux<WebhookDelivery> listDeliveries(@PathVariable final String subscriptionId) {

        return flux(getReactiveWebhookDeliveryPort().findBySubscription(subscriptionId, tenantOrNull()));
    }

    /**
     * Makes a failed delivery due again.
     *
     * @param  deliveryId the delivery identifier.
     * @return            the requeued delivery, or {@code 404} when it is
     *                    not the tenant's.
     */
    @PostMapping("/webhooks/deliveries/{deliveryId}/replay")
    default Mono<ResponseEntity<WebhookDelivery>> replayDelivery(@PathVariable final String deliveryId) {

        return flux(getReactiveWebhookDeliveryPort().replay(deliveryId, tenantOrNull())).next()
            .map(ResponseEntity::ok)
            .defaultIfEmpty(ResponseEntity.notFound().build());
    }

    /**
     * Returns the registry the endpoints are held in.
     *
     * @return the reactive subscription registry.
     */
    ReactiveWebhookSubscriptionPort getReactiveWebhookSubscriptionPort();

    /**
     * Returns the record the deliveries are held in.
     *
     * @return the reactive delivery record.
     */
    ReactiveWebhookDeliveryPort getReactiveWebhookDeliveryPort();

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

    private static <T> Flux<T> flux(final Flow.Publisher<T> publisher) {

        return ReactorFlow.toFlux(publisher);
    }

    private static ResponseEntity<Void> removalResponse(final boolean removed) {

        if (removed) {

            return ResponseEntity.noContent().build();
        }
        return ResponseEntity.notFound().build();
    }
}
