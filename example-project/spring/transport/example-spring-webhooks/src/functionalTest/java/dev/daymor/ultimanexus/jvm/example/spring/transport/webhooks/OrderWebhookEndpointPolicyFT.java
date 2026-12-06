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

package dev.daymor.ultimanexus.jvm.example.spring.transport.webhooks;

import java.net.InetAddress;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.client.RestTestClient;

import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookEndpointPolicy;
import dev.daymor.ultimanexus.jvm.example.spring.transport.webhooks.persistence.OrderRepository;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * Proves the endpoint policy of a webhook subscription with the default settings: a registration naming the
 * loopback, a private or link-local address (the cloud metadata service) in any spelling is refused, a public
 * https host is accepted, and a host that was public at registration and resolves to a private address by the time
 * an event is delivered receives nothing.
 *
 * <p>
 * Host names are resolved by a test resolver so the rebinding can be staged without a DNS server; the policy
 * itself is the framework's, with the default schemes and address rules.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@Import({
    PostgresContainerTestConfig.class, OrderWebhookEndpointPolicyFT.StagedDns.class
})
@AutoConfigureRestTestClient
@TestPropertySource(properties = "ultima-nexus.security.filter-chain.enabled=false")
@ActiveProfiles("test")
class OrderWebhookEndpointPolicyFT {

    /** The subscription registry. */
    private static final String SUBSCRIPTIONS = "/api/orders/webhooks/subscriptions";

    /** The order endpoint. */
    private static final String ORDERS = "/api/orders";

    /** The address the staged host resolves to at first. */
    private static final String PUBLIC_ADDRESS = ip(93, 184, 216, 34);

    /** A private address a host may be moved to. */
    private static final String PRIVATE_ADDRESS = ip(10, 1, 2, 3);

    /** The cloud metadata address a host may be moved to. */
    private static final String METADATA_ADDRESS = ip(169, 254, 169, 254);

    /** A host name resolved by the staged resolver. */
    private static final String HOOK_HOST = "hook.example.test";

    /** The address the staged host resolves to; flipped to simulate DNS rebinding. */
    private static final AtomicReference<String> ANSWER = new AtomicReference<>(PUBLIC_ADDRESS);

    /** How long a delivery attempt may take to be recorded. */
    private static final Duration TIMEOUT = Duration.ofSeconds(30);

    /** Drives the running application over HTTP. */
    @Autowired
    private RestTestClient client;

    /** Removes the orders a test created. */
    @Autowired
    private OrderRepository orders;

    @AfterEach
    void restoreDns() {

        ANSWER.set(PUBLIC_ADDRESS);
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "https://127.0.0.1/hook", "https://localhost/hook", "https://[::1]/hook", "https://[::ffff:127.0.0.1]/hook",
        "https://[::ffff:7f00:1]/hook", "https://169.254.169.254/latest/meta-data",
        "https://[::ffff:169.254.169.254]/latest", "https://[fd00::1]/hook", "https://10.0.0.5:8443/hook",
        "https://192.168.1.1/hook", "https://172.16.0.1/hook", "https://100.64.0.1/hook", "https://0.0.0.0/hook",
        "https://2130706433/hook", "https://127.1/hook", "http://93.184.216.34/hook", "ftp://93.184.216.34/hook",
        "https://user:secret@93.184.216.34/hook"
    })
    void shouldRefuseRegisteringAnEndpointTheServerMustNotCall(final String endpoint) {

        register(endpoint).expectStatus().isBadRequest();
    }

    @Test
    void shouldRefuseRegisteringHostThatResolvesToPrivateAddress() {

        ANSWER.set(PRIVATE_ADDRESS);

        register(stagedEndpoint()).expectStatus().isBadRequest();
        assertThat(subscriptionCount()).isZero();
    }

    @Test
    void shouldAcceptRegisteringPublicHttpsEndpoint() {

        final Map<String, Object> registration = registerPublic();

        assertThat(registration).containsKey("secret");
        deleteSubscription(subscriptionIdOf(registration));
    }

    @Test
    void shouldRecordTheDeliveryAsRefusedWhenTheHostResolvesToPrivateAddressAfterRegistration() {

        final Map<String, Object> registration = registerPublic();
        final String subscriptionId = subscriptionIdOf(registration);
        ANSWER.set(METADATA_ADDRESS);

        final String orderId = createOrder();

        await().atMost(TIMEOUT)
            .untilAsserted(() -> assertThat(errorsOf(subscriptionId)).anyMatch(error -> error.contains("refused")));

        orders.deleteById(UUID.fromString(orderId));
        deleteSubscription(subscriptionId);
    }

    private RestTestClient.ResponseSpec register(final String endpoint) {

        return client.post()
            .uri(SUBSCRIPTIONS)
            .body(Map.of("endpoint", endpoint, "eventTypes", List.of("Order.CREATED")))
            .exchange();
    }

    private Map<String, Object> registerPublic() {

        final Map<String,
            Object> registration = register(stagedEndpoint()).expectStatus()
                .isCreated()
                .expectBody(new ParameterizedTypeReference<Map<String, Object>>() {})
                .returnResult()
                .getResponseBody();
        assertThat(registration).isNotNull();
        return registration;
    }

    private int subscriptionCount() {

        final List<Map<String, Object>> subscriptions = client.get()
            .uri(SUBSCRIPTIONS)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody(new ParameterizedTypeReference<List<Map<String, Object>>>() {})
            .returnResult()
            .getResponseBody();
        assertThat(subscriptions).isNotNull();
        return subscriptions.size();
    }

    private String createOrder() {

        final Map<String,
            Object> created = client.post()
                .uri(ORDERS)
                .body(Map.of("reference", "ORD-POLICY", "status", "new"))
                .exchange()
                .expectStatus()
                .isCreated()
                .expectBody(new ParameterizedTypeReference<Map<String, Object>>() {})
                .returnResult()
                .getResponseBody();
        assertThat(created).isNotNull();
        return String.valueOf(created.get("id"));
    }

    private List<String> errorsOf(final String subscriptionId) {

        final List<Map<String, Object>> deliveries = client.get()
            .uri(SUBSCRIPTIONS + "/" + subscriptionId + "/deliveries")
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody(new ParameterizedTypeReference<List<Map<String, Object>>>() {})
            .returnResult()
            .getResponseBody();
        assertThat(deliveries).isNotNull();
        return deliveries.stream().map(delivery -> String.valueOf(attemptOf(delivery).get("error"))).toList();
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> attemptOf(final Map<String, Object> delivery) {

        return (Map<String, Object>) delivery.get("attempt");
    }

    @SuppressWarnings("unchecked")
    private static String subscriptionIdOf(final Map<String, Object> registration) {

        return String.valueOf(((Map<String, Object>) registration.get("subscription")).get("id"));
    }

    private void deleteSubscription(final String subscriptionId) {

        client.delete().uri(SUBSCRIPTIONS + "/" + subscriptionId).exchange().expectStatus().isNoContent();
    }

    private static String ip(final int... octets) {

        return Arrays.stream(octets).mapToObj(String::valueOf).collect(Collectors.joining("."));
    }

    private static String stagedEndpoint() {

        return "https://" + HOOK_HOST + "/hook";
    }

    /** Replaces the policy's resolver so one host name can be moved from a public to a private address. */
    @TestConfiguration(proxyBeanMethods = false)
    static class StagedDns {

        @Bean
        WebhookEndpointPolicy webhookEndpointPolicy() {

            return new WebhookEndpointPolicy(Set.of("https"), false, false, host -> {

                if (HOOK_HOST.equals(host)) {

                    return new InetAddress[] {
                        InetAddress.getByName(ANSWER.get())
                    };
                }
                return InetAddress.getAllByName(host);
            });
        }
    }
}
