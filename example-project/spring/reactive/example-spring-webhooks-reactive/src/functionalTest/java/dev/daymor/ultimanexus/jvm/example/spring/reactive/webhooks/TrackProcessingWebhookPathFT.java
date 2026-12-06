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

package dev.daymor.ultimanexus.jvm.example.spring.reactive.webhooks;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Functional test for the registry path of a reactive entity with a multi-word
 * name.
 *
 * <p>
 * {@code TrackProcessing} leaves {@code @WebhookSubscribable(path)} empty, so
 * its registry must sit under the path the entity itself is served at:
 * {@code /track-processings}, not a lower-cased concatenation of the name.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@Import(PostgresContainerTestConfig.class)
@TestPropertySource(properties = {
    "ultima-nexus.security.filter-chain.enabled=false", "ultima-nexus.webhook.endpoint.allowed-schemes=http,https",
    "ultima-nexus.webhook.endpoint.allow-private-addresses=true"
})
@ActiveProfiles("test")
class TrackProcessingWebhookPathFT {

    /** The request field naming the endpoint. */
    private static final String ENDPOINT = "endpoint";

    /** The one event type the entity offers. */
    private static final String CREATED = "TrackProcessing.CREATED";

    /** The path the subscription registry is served at by default. */
    private static final String SUBSCRIPTIONS = "/api/track-processings/webhooks/subscriptions";

    /** The randomly assigned reactive server port. */
    @LocalServerPort
    private int port;

    @Test
    void shouldRegisterAtTheKebabCasePluralPathWhenNoPathIsDeclared() {

        final WebTestClient client = WebTestClient.bindToServer().baseUrl("http://localhost:" + port).build();
        final Map<String,
            Object> registration = client.post()
                .uri(SUBSCRIPTIONS)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of(ENDPOINT, "http://127.0.0.1:9/hooks", "eventTypes", List.of(CREATED)))
                .exchange()
                .expectStatus()
                .isCreated()
                .expectBody(new ParameterizedTypeReference<Map<String, Object>>() {})
                .returnResult()
                .getResponseBody();

        assertThat(registration).isNotNull();
        final String id = String.valueOf(((Map<?, ?>) registration.get("subscription")).get("id"));
        client.delete().uri(SUBSCRIPTIONS + "/" + id).exchange().expectStatus().isNoContent();
    }
}
