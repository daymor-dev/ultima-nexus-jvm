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

import java.io.IOException;
import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import dev.daymor.ultimanexus.jvm.application.contract.webhook.EntityRef;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookDispatchResult;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookEndpointPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookEvent;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookSignature;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookSubscription;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

/**
 * Unit tests for {@link HttpWebhookDispatcher}, driven through a
 * {@link MockRestServiceServer} bound to the builder the dispatcher builds its
 * client from.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class HttpWebhookDispatcherTest {

    /** The endpoint the subscriber registered. */
    private static final URI ENDPOINT = URI.create("http://subscriber.test/hooks");

    /** The type of the delivered event, which the subscription accepts. */
    private static final String EVENT_TYPE = "order.created";

    /** The identifier of the delivered event. */
    private static final String EVENT_ID = "evt_1";

    /** The body the event carries, which the signature covers. */
    private static final String BODY = "{\"reference\":\"ORD-1\",\"note\":\"café\"}";

    /** The signature value the stub signer produces. */
    private static final String SIGNATURE = "v1,signature";

    /** The send timestamp the stub signer produces. */
    private static final String TIMESTAMP = "0";

    /** A public address. */
    private static final byte[] PUBLIC_OCTETS = {
        93, (byte) 184, (byte) 216, 34
    };

    /** The cloud metadata address. */
    private static final byte[] METADATA_OCTETS = {
        (byte) 169, (byte) 254, (byte) 169, (byte) 254
    };

    /** The loopback address. */
    private static final byte[] LOOPBACK_OCTETS = {
        127, 0, 0, 1
    };

    /** The word a refused delivery's detail carries. */
    private static final String REFUSED = "refused";

    /** The address the subscriber host resolves to. */
    private final AtomicReference<InetAddress> resolvesTo = new AtomicReference<>(publicAddress());

    /** The stand-in subscriber. */
    private MockRestServiceServer server;

    /** The dispatcher under test. */
    private HttpWebhookDispatcher dispatcher;

    /**
     * Returns the public address the subscriber host starts out resolving to.
     *
     * @return the address.
     */
    private static InetAddress publicAddress() {

        try {

            return InetAddress.getByAddress(PUBLIC_OCTETS);
        } catch (final UnknownHostException exception) {

            throw new IllegalStateException(exception);
        }
    }

    @BeforeEach
    void bindServer() {

        final RestClient.Builder builder = RestClient.builder();
        // Bound before the dispatcher builds its client: a client built first would keep the real request factory.
        server = MockRestServiceServer.bindTo(builder).build();
        dispatcher = new HttpWebhookDispatcher(builder,
            (eventId, sentAt, payload, secret) -> new WebhookSignature(eventId, TIMESTAMP, SIGNATURE),
            Clock.fixed(Instant.EPOCH, ZoneOffset.UTC),
            new WebhookEndpointPolicy(Set.of("http", "https"), false, false, host -> new InetAddress[] {
                resolvesTo.get()
            }));
    }

    @Test
    void shouldRefuseToSendWhenHostResolvesToPrivateAddress() throws UnknownHostException {

        resolvesTo.set(InetAddress.getByAddress(METADATA_OCTETS));

        final WebhookDispatchResult result = deliver();

        assertThat(result.accepted()).isFalse();
        assertThat(result.statusCode()).isNull();
        assertThat(result.detail()).contains(REFUSED)
            .contains(InetAddress.getByAddress(METADATA_OCTETS).getHostAddress());
        // No expectation was declared, so a request that went out would have failed the server.
        server.verify();
    }

    // DNS rebinding: the endpoint was acceptable when registered and resolves to the loopback by delivery time.
    @Test
    void shouldRefuseToSendWhenHostIsRebindToLoopbackAfterRegistration() throws UnknownHostException {

        server.expect(requestTo(ENDPOINT)).andRespond(withSuccess());
        assertThat(deliver().accepted()).isTrue();

        resolvesTo.set(InetAddress.getByAddress(LOOPBACK_OCTETS));

        assertThat(deliver().detail()).contains(REFUSED);
    }

    @Test
    void shouldSendTheSignatureHeadersWhenDelivering() {

        server.expect(requestTo(ENDPOINT))
            .andExpect(method(HttpMethod.POST))
            .andExpect(header(WebhookSignature.ID_HEADER, EVENT_ID))
            .andExpect(header(WebhookSignature.TIMESTAMP_HEADER, TIMESTAMP))
            .andExpect(header(WebhookSignature.SIGNATURE_HEADER, SIGNATURE))
            .andRespond(withSuccess());

        deliver();

        server.verify();
    }

    @Test
    void shouldSendTheExactSignedBytesWhenDelivering() {

        server.expect(requestTo(ENDPOINT))
            .andExpect(content().bytes(BODY.getBytes(StandardCharsets.UTF_8)))
            .andRespond(withSuccess());

        deliver();

        // A body re-rendered on the way out would carry a signature the consumer cannot reproduce.
        server.verify();
    }

    @Test
    void shouldReportAcceptedWhenTheEndpointAnswersSuccess() {

        server.expect(requestTo(ENDPOINT)).andRespond(withStatus(HttpStatus.NO_CONTENT));

        final WebhookDispatchResult result = deliver();

        assertThat(result.accepted()).isTrue();
    }

    @Test
    void shouldReportTheFailedStatusWithoutThrowingWhenTheEndpointAnswersServerError() {

        server.expect(requestTo(ENDPOINT)).andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));

        final WebhookDispatchResult result = deliver();

        assertThat(result).extracting(WebhookDispatchResult::accepted, WebhookDispatchResult::statusCode)
            .containsExactly(false, HttpStatus.SERVICE_UNAVAILABLE.value());
    }

    @Test
    void shouldReportUnreachableWithoutThrowingWhenTheConnectionFails() {

        server.expect(requestTo(ENDPOINT)).andRespond(withException(new IOException("connection refused")));

        final WebhookDispatchResult result = deliver();

        assertThat(result).extracting(WebhookDispatchResult::accepted, WebhookDispatchResult::statusCode)
            .containsExactly(false, null);
    }

    private WebhookDispatchResult deliver() {

        return dispatcher.dispatch(WebhookSubscription.of("sub_1", ENDPOINT, List.of(EVENT_TYPE), null),
            WebhookEvent.of(EVENT_ID, EVENT_TYPE, EntityRef.of("Order", "42"), BODY), "secret");
    }
}
