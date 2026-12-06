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

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.Objects;

import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookDispatchPort;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookDispatchResult;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookEndpointPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookEndpointRejectedException;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookEvent;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookSignature;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookSigner;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookSubscription;

/**
 * Signs one delivery and POSTs it to the subscriber's own URL.
 *
 * <p>
 * Deliveries go through a {@link RestClient} built like the framework's other
 * outbound clients, so the connect and read timeouts, SSL bundle, redirect
 * policy and every {@code RestClientCustomizer} the application declares — an
 * interceptor, a bound {@code MockRestServiceServer} — apply to them too. It
 * is not the framework's service-oriented HTTP port, because the two solve
 * different problems: that port resolves a known logical service through
 * discovery, while a managed webhook targets whatever absolute URL an
 * external consumer registered.
 * </p>
 *
 * <p>
 * The body is sent as the exact bytes the signature was computed over rather
 * than handed to a message converter to render: a signature over a different
 * rendering of the same data is one the consumer cannot reproduce.
 * </p>
 *
 * <p>
 * A misbehaving endpoint never throws. An unreachable host, a timeout and a
 * {@code 500} are all ordinary outcomes of calling a system this application
 * does not control, so each is reported as a failed result the pipeline can
 * schedule a retry from.
 * </p>
 *
 * {@snippet :
 *
 * HttpWebhookDispatcher dispatcher = new HttpWebhookDispatcher(restClientBuilder, signer, Clock.systemUTC(), policy);
 *
 * WebhookDispatchResult result = dispatcher.dispatch(subscription, event, secret);
 * }
 *
 * @author Malcolm Rozé
 * @see    WebhookDispatchPort
 * @since  0.9.0
 */
public class HttpWebhookDispatcher implements WebhookDispatchPort {

    /** The prefix naming the endpoint in a failure detail. */
    private static final String ENDPOINT_PREFIX = "endpoint ";

    /** The client every delivery is issued through. */
    private final RestClient restClient;

    /** Produces the signature a consumer verifies with. */
    private final WebhookSigner signer;

    /** The clock the send timestamp is read from. */
    private final Clock clock;

    /** The policy every endpoint is checked against, with its host resolved afresh, before a send. */
    private final WebhookEndpointPolicy endpointPolicy;

    /**
     * Creates a dispatcher whose client is built from the given builder.
     *
     * <p>
     * It takes the builder rather than a client so the dispatcher owns the
     * client it issues deliveries through: nothing outside can reconfigure it
     * after construction. The builder carries the per-attempt timeouts in its
     * request factory.
     * </p>
     *
     * @param restClientBuilder the builder the delivery client is built from.
     * @param signer            produces the delivery's signature.
     * @param clock             the clock send timestamps are read from.
     * @param endpointPolicy    the policy an endpoint must satisfy at delivery time.
     */
    public HttpWebhookDispatcher(
        final RestClient.Builder restClientBuilder, final WebhookSigner signer, final Clock clock,
        final WebhookEndpointPolicy endpointPolicy) {

        this.restClient = Objects.requireNonNull(restClientBuilder, "restClientBuilder").build();
        this.signer = Objects.requireNonNull(signer, "signer");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.endpointPolicy = Objects.requireNonNull(endpointPolicy, "endpointPolicy");
    }

    @Override
    public WebhookDispatchResult dispatch(
        final WebhookSubscription subscription, final WebhookEvent event, final String secret) {

        final URI endpoint = subscription.endpoint();

        try {

            endpointPolicy.requireDeliverable(endpoint);
        } catch (final WebhookEndpointRejectedException exception) {

            return WebhookDispatchResult
                .unreachable(ENDPOINT_PREFIX + endpoint + " refused: " + exception.getMessage());
        }
        final String body = event.payload();
        final WebhookSignature signature = signer.sign(event.id(), clock.instant(), body, secret);

        try {

            final int status = restClient.post()
                .uri(endpoint)
                .contentType(MediaType.APPLICATION_JSON)
                .header(WebhookSignature.ID_HEADER, signature.id())
                .header(WebhookSignature.TIMESTAMP_HEADER, signature.timestamp())
                .header(WebhookSignature.SIGNATURE_HEADER, signature.signature())
                .body(body.getBytes(StandardCharsets.UTF_8))
                .exchangeForRequiredValue((request, response) -> response.getStatusCode().value());
            return WebhookDispatchResult.of(status, ENDPOINT_PREFIX + endpoint + " answered " + status);
        } catch (final IllegalArgumentException | RestClientException exception) {

            return WebhookDispatchResult.unreachable(ENDPOINT_PREFIX + endpoint + " unreachable: " + exception);
        }
    }
}
