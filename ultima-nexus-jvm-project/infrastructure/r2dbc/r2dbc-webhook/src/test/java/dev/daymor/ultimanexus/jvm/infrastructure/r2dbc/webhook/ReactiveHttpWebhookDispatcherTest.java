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

import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import dev.daymor.ultimanexus.jvm.application.contract.webhook.EntityRef;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookDispatchResult;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookEndpointPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookEvent;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookSignature;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookSubscription;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the endpoint policy at the reactive dispatcher: a refused endpoint is reported without a request,
 * and an accepted one is sent.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveHttpWebhookDispatcherTest {

    /** The endpoint the subscription names. */
    private static final URI ENDPOINT = URI.create("https://subscriber.test/hooks");

    /** The word a refused delivery's detail carries. */
    private static final String REFUSED = "refused";

    /** A public address. */
    private static final byte[] PUBLIC = {
        93, (byte) 184, (byte) 216, 34
    };

    /** A private address. */
    private static final byte[] PRIVATE = {
        10, 1, 2, 3
    };

    /** The cloud metadata address. */
    private static final byte[] METADATA = {
        (byte) 169, (byte) 254, (byte) 169, (byte) 254
    };

    /** The event type. */
    private static final String EVENT_TYPE = "Order.CREATED";

    /** How many requests reached the client. */
    private final AtomicInteger requests = new AtomicInteger();

    /** The address the subscriber host resolves to. */
    private final AtomicReference<InetAddress> resolvesTo = new AtomicReference<>(address(PUBLIC));

    @Test
    void shouldSendWhenHostResolvesToPublicAddress() {

        StepVerifier.create(dispatch()).assertNext(result -> assertThat(result.accepted()).isTrue()).verifyComplete();
        assertThat(requests).hasValue(1);
    }

    @Test
    void shouldSendNothingWhenHostResolvesToPrivateAddress() {

        resolvesTo.set(address(PRIVATE));

        StepVerifier.create(dispatch()).assertNext(result -> {

            assertThat(result.accepted()).isFalse();
            assertThat(result.detail()).contains(REFUSED).contains(address(PRIVATE).getHostAddress());
        }).verifyComplete();
        assertThat(requests).hasValue(0);
    }

    // DNS rebinding: public when registered, the metadata service when delivered.
    @Test
    void shouldSendNothingWhenHostIsRebindToMetadataServiceAfterEarlierDelivery() {

        StepVerifier.create(dispatch()).expectNextCount(1).verifyComplete();
        resolvesTo.set(address(METADATA));

        StepVerifier.create(dispatch())
            .assertNext(result -> assertThat(result.detail()).contains(REFUSED))
            .verifyComplete();
        assertThat(requests).hasValue(1);
    }

    private Mono<WebhookDispatchResult> dispatch() {

        final WebClient.Builder builder = WebClient.builder().exchangeFunction(request -> {

            requests.incrementAndGet();
            return Mono.just(ClientResponse.create(HttpStatus.OK).build());
        });
        final ReactiveHttpWebhookDispatcher dispatcher = new ReactiveHttpWebhookDispatcher(builder,
            (eventId, sentAt, payload, secret) -> new WebhookSignature(eventId, "0", "v1,sig"),
            Clock.fixed(Instant.EPOCH, ZoneOffset.UTC), Duration.ofSeconds(5),
            new WebhookEndpointPolicy(Set.of("https"), false, false, host -> new InetAddress[] {
                resolvesTo.get()
            }));
        final WebhookSubscription subscription
            = new WebhookSubscription("sub_1", ENDPOINT, List.of(EVENT_TYPE), null, true, null, Instant.EPOCH);
        final WebhookEvent event = WebhookEvent.of("evt_1", EVENT_TYPE, EntityRef.of("Order", "1"), "{}");
        return ReactorFlow.toFlux(dispatcher.dispatch(subscription, event, "secret")).next();
    }

    private static InetAddress address(final byte[] octets) {

        try {

            return InetAddress.getByAddress(octets);
        } catch (final UnknownHostException exception) {

            throw new IllegalStateException(exception);
        }
    }
}
