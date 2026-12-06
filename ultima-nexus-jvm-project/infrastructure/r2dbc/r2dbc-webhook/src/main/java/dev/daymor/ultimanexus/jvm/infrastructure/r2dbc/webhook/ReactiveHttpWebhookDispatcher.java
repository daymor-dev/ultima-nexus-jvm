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

package dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.webhook;

import java.net.URI;
import java.time.Clock;
import java.time.Duration;
import java.util.concurrent.Flow;

import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import dev.daymor.ultimanexus.jvm.application.contract.webhook.ReactiveWebhookDispatchPort;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookDispatchResult;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookEndpointPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookEndpointRejectedException;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookEvent;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookSignature;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookSigner;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookSubscription;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Signs one delivery and POSTs it without blocking the event loop.
 *
 * <p>
 * The reactive peer of the blocking dispatcher, and identical in what it
 * guarantees: the signature covers the exact transmitted body, and a
 * misbehaving endpoint produces a failed result rather than an error signal —
 * terminating the stream would stop every other subscriber's delivery too.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<WebhookDispatchResult> result = dispatcher.dispatch(subscription, event, secret);
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveWebhookDispatchPort
 * @since  0.9.0
 */
public class ReactiveHttpWebhookDispatcher implements ReactiveWebhookDispatchPort {

    /** The JSON media type every delivery is sent as. */
    private static final String APPLICATION_JSON = "application/json";

    /** The prefix naming the endpoint in a failure detail. */
    private static final String ENDPOINT_PREFIX = "endpoint ";

    /** The client every delivery is issued through. */
    private final WebClient webClient;

    /** Produces the signature a consumer verifies with. */
    private final WebhookSigner signer;

    /** The clock the send timestamp is read from. */
    private final Clock clock;

    /** How long one attempt may take before it is abandoned. */
    private final Duration timeout;

    /** The policy every endpoint is checked against, with its host resolved afresh, before a send. */
    private final WebhookEndpointPolicy endpointPolicy;

    /**
     * Creates a dispatcher whose client is built from the given builder.
     *
     * <p>
     * It takes the builder rather than a client so the dispatcher owns the
     * client it issues deliveries through: nothing outside can reconfigure it
     * after construction.
     * </p>
     *
     * @param webClientBuilder the builder the delivery client is built from.
     * @param signer           produces the delivery's signature.
     * @param clock            the clock send timestamps are read from.
     * @param timeout          how long one attempt may take.
     * @param endpointPolicy   the policy an endpoint must satisfy at delivery time.
     */
    public ReactiveHttpWebhookDispatcher(
        final WebClient.Builder webClientBuilder, final WebhookSigner signer, final Clock clock, final Duration timeout,
        final WebhookEndpointPolicy endpointPolicy) {

        this.webClient = webClientBuilder.build();
        this.signer = signer;
        this.clock = clock;
        this.timeout = timeout;
        this.endpointPolicy = endpointPolicy;
    }

    @Override
    public Flow.Publisher<WebhookDispatchResult> dispatch(
        final WebhookSubscription subscription, final WebhookEvent event, final String secret) {

        final URI endpoint = subscription.endpoint();
        // Resolving the host blocks, so the check runs off the event loop; the connection itself is filtered by
        // address as well, so a host that changes its answer between the check and the connect is still refused.
        final Mono<WebhookDispatchResult> result = Mono.fromRunnable(() -> endpointPolicy.requireDeliverable(endpoint))
            .subscribeOn(Schedulers.boundedElastic())
            .then(Mono.defer(() -> send(endpoint, event, secret)))
            .onErrorResume(WebhookEndpointRejectedException.class, refused -> Mono.just(
                WebhookDispatchResult.unreachable(ENDPOINT_PREFIX + endpoint + " refused: " + refused.getMessage())));
        return ReactorFlow.toFlow(result);
    }

    private Mono<WebhookDispatchResult> send(final URI endpoint, final WebhookEvent event, final String secret) {

        final String body = event.payload();
        final WebhookSignature signature = signer.sign(event.id(), clock.instant(), body, secret);
        return webClient.post()
            .uri(endpoint)
            .header("Content-Type", APPLICATION_JSON)
            .header(WebhookSignature.ID_HEADER, signature.id())
            .header(WebhookSignature.TIMESTAMP_HEADER, signature.timestamp())
            .header(WebhookSignature.SIGNATURE_HEADER, signature.signature())
            .bodyValue(body)
            .exchangeToMono(response -> response.releaseBody()
                .thenReturn(WebhookDispatchResult.of(response.statusCode().value(),
                    ENDPOINT_PREFIX + endpoint + " answered " + response.statusCode().value())))
            .timeout(timeout)
            .onErrorResume(error -> Mono
                .just(WebhookDispatchResult.unreachable(ENDPOINT_PREFIX + endpoint + " unreachable: " + error)));
    }
}
