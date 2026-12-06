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

import java.net.InetAddress;
import java.net.URI;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Flow;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.reactivestreams.Publisher;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import reactor.adapter.JdkFlowAdapter;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import dev.daymor.ultimanexus.jvm.application.contract.webhook.ReactiveWebhookDeliveryPort;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.ReactiveWebhookSubscriptionPort;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.SubscriptionRequest;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookEndpointPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookRegistration;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookSecret;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookSubscription;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;

/**
 * Unit tests for {@link ReactiveControllerWebhookSubscription}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class ReactiveControllerWebhookSubscriptionTest {

    /** The tenant the controller under test serves. */
    private static final String TENANT = "acme";

    /** The subscription identifier used in the lookup cases. */
    private static final String SUBSCRIPTION_ID = "sub_1";

    /** A public address the consumer host resolves to. */
    private static final byte[] PUBLIC = {
        93, (byte) 184, (byte) 216, 34
    };

    /** The endpoint deliveries are POSTed to. */
    private static final URI ENDPOINT = URI.create("https://consumer.example.com/hooks");

    /** The event type the subscription wants. */
    private static final String EVENT_TYPE = "Order.CREATED";

    /** The secret returned when registering. */
    private static final String SECRET = "whsec_abc";

    /** The secret a rotation replaces the registered one with. */
    private static final String ROTATED_SECRET = "whsec_rotated";

    /** The registry the controller reads and writes. */
    @Mock
    private ReactiveWebhookSubscriptionPort subscriptions;

    /** The delivery record the controller reads. */
    @Mock
    private ReactiveWebhookDeliveryPort deliveries;

    @Test
    void shouldAnswerCreatedWithTheSecretWhenRegistering() {

        final WebhookRegistration registration = new WebhookRegistration(subscription(), SECRET);
        given(subscriptions.register(ENDPOINT, List.of(EVENT_TYPE), TENANT, null))
            .willReturn(flow(Mono.just(registration)));

        StepVerifier
            .create(controller().registerSubscription(new SubscriptionRequest(ENDPOINT, List.of(EVENT_TYPE), null)))
            .assertNext(response -> {

                assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
                assertThat(response.getBody()).isNotNull();
                assertThat(response.getBody().secret()).isEqualTo(SECRET);
            })
            .verifyComplete();
    }

    @Test
    void shouldRefuseTheRegistrationAndStoreNothingWhenTheEndpointIsPrivate() {

        final URI metadata = URI.create("https://[::ffff:169.254.169.254]/latest/meta-data");

        StepVerifier
            .create(controller().registerSubscription(new SubscriptionRequest(metadata, List.of(EVENT_TYPE), null)))
            .expectErrorSatisfies(error -> assertThat(error).isInstanceOf(ResponseStatusException.class)
                .extracting(refused -> ((ResponseStatusException) refused).getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST))
            .verify();
        then(subscriptions).shouldHaveNoInteractions();
    }

    @Test
    void shouldScopeTheListingToTheCallingTenantWhenListing() {

        given(subscriptions.findAll(TENANT)).willReturn(flow(Flux.just(subscription())));

        StepVerifier.create(controller().listSubscriptions()).expectNextCount(1).verifyComplete();

        // The tenant is what keeps one consumer from seeing another's endpoints.
        then(subscriptions).should().findAll(TENANT);
    }

    @Test
    void shouldAnswerNotFoundWhenTheSubscriptionBelongsToAnotherTenant() {

        given(subscriptions.find(SUBSCRIPTION_ID, TENANT)).willReturn(flow(Flux.empty()));

        StepVerifier.create(controller().findSubscription(SUBSCRIPTION_ID))
            .assertNext(response -> assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND))
            .verifyComplete();
    }

    @Test
    void shouldAnswerTheNewSecretWhenRotating() {

        given(subscriptions.rotateSecret(SUBSCRIPTION_ID, TENANT)).willReturn(flow(Mono.just(ROTATED_SECRET)));

        // The rotation's answer is the only one that carries the new secret, so it must be in the body.
        StepVerifier.create(controller().rotateSecret(SUBSCRIPTION_ID)).assertNext(response -> {

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(response.getBody()).isEqualTo(new WebhookSecret(ROTATED_SECRET));
        }).verifyComplete();
    }

    @Test
    void shouldAnswerNotFoundWhenRotatingAnotherTenantsSecret() {

        given(subscriptions.rotateSecret(SUBSCRIPTION_ID, TENANT)).willReturn(flow(Mono.empty()));

        StepVerifier.create(controller().rotateSecret(SUBSCRIPTION_ID))
            .assertNext(response -> assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND))
            .verifyComplete();
    }

    @Test
    void shouldAnswerNoContentWhenTheSubscriptionIsRevoked() {

        given(subscriptions.delete(SUBSCRIPTION_ID, TENANT)).willReturn(flow(Mono.just(true)));

        StepVerifier.create(controller().deleteSubscription(SUBSCRIPTION_ID))
            .assertNext(response -> assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT))
            .verifyComplete();
    }

    @Test
    void shouldAnswerNotFoundWhenRevokingAnotherTenantsSubscription() {

        given(subscriptions.delete(SUBSCRIPTION_ID, TENANT)).willReturn(flow(Mono.just(false)));

        StepVerifier.create(controller().deleteSubscription(SUBSCRIPTION_ID))
            .assertNext(response -> assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND))
            .verifyComplete();
    }

    private ReactiveControllerWebhookSubscription controller() {

        return new TestController(subscriptions, deliveries, TENANT);
    }

    private static WebhookSubscription subscription() {

        return new WebhookSubscription(SUBSCRIPTION_ID, ENDPOINT, List.of(EVENT_TYPE), TENANT, true, null,
            Instant.EPOCH);
    }

    private static <T> Flow.Publisher<T> flow(final Publisher<T> publisher) {

        return JdkFlowAdapter.publisherToFlowPublisher(publisher);
    }

    /**
     * A minimal controller binding the mocked ports.
     *
     * @param  subscriptions the registry.
     * @param  deliveries    the delivery record.
     * @param  tenant        the calling tenant.
     * @author               Malcolm Rozé
     * @since                0.9.0
     */
    private record TestController(
        ReactiveWebhookSubscriptionPort subscriptions, ReactiveWebhookDeliveryPort deliveries, String tenant)
        implements ReactiveControllerWebhookSubscription {

        @Override
        public ReactiveWebhookSubscriptionPort getReactiveWebhookSubscriptionPort() {

            return subscriptions;
        }

        @Override
        public ReactiveWebhookDeliveryPort getReactiveWebhookDeliveryPort() {

            return deliveries;
        }

        @Override
        public String getTenant() {

            return tenant;
        }

        @Override
        public WebhookEndpointPolicy getWebhookEndpointPolicy() {

            return new WebhookEndpointPolicy(Set.of("https"), false, false, host -> {

                if (ENDPOINT.getHost().equals(host)) {

                    return new InetAddress[] {
                        InetAddress.getByAddress(PUBLIC)
                    };
                }
                return InetAddress.getAllByName(host);
            });
        }
    }
}
