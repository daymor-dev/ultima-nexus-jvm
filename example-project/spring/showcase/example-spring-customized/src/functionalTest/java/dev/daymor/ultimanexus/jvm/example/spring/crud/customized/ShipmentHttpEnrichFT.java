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

package dev.daymor.ultimanexus.jvm.example.spring.crud.customized;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.restclient.RestClientCustomizer;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.client.RequestExpectationManager;
import org.springframework.test.web.client.SimpleRequestExpectationManager;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.web.client.RestClient;

import dev.daymor.ultimanexus.jvm.example.spring.crud.customized.security.AuthenticatedFtTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withCreatedEntity;

/**
 * Functional coverage of the store-keeping HTTP call on the {@link Shipment}
 * surface.
 *
 * <p>
 * {@code Shipment} carries {@code @PersistJpa} <em>and</em> {@code @CallHttp(service =
 * "logistics", path = "/shipments")}, so a REST {@code POST /shipments} persists the
 * entity through its JPA store and the generated {@code ShipmentService} forwards the
 * persisted row to the downstream {@code logistics} service through the vendor-neutral
 * {@code HttpClientPort} in the same write transaction. A {@link MockRestServiceServer}
 * bound through a {@link RestClientCustomizer} stands in for the downstream service: the
 * test asserts the adapter issued a {@code POST} to the configured base URL plus
 * {@code /shipments} and that a follow-up {@code GET} reads the persisted row back —
 * proving the store is kept and the downstream call ran around the persisted write.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = "ultima-nexus.http.services.logistics.base-url=https://logistics.internal")
@AutoConfigureRestTestClient
@Import({
    PostgresContainerTestConfig.class, ShipmentHttpEnrichFT.MockLogisticsConfig.class, AuthenticatedFtTestConfig.class
})
@ActiveProfiles("test")
class ShipmentHttpEnrichFT {

    /** HTTP base path for the generated controller. */
    private static final String SHIPMENTS_PATH = "/api/shipments";

    /** The downstream logistics service endpoint the adapter calls. */
    private static final String LOGISTICS_ENDPOINT = "https://logistics.internal/shipments";

    /** Request body posting a single shipment by its tracking reference. */
    private static final String REQUEST_BODY = "{\"tracking\":\"Z-1\"}";

    /** The REST client driving the writes and reads. */
    @Autowired
    private RestTestClient client;

    /** The mock downstream server whose expectations the adapter's client is checked against. */
    @Autowired
    private MockRestServiceServer downstream;

    @Test
    void shouldPersistAndCallDownstreamWhenPosted() {

        downstream.expect(requestTo(LOGISTICS_ENDPOINT))
            .andExpect(method(HttpMethod.POST))
            .andRespond(withCreatedEntity(null));

        final String location = client.post()
            .uri(SHIPMENTS_PATH)
            .contentType(MediaType.APPLICATION_JSON)
            .body(REQUEST_BODY)
            .exchange()
            .expectStatus()
            .isCreated()
            .returnResult(Void.class)
            .getResponseHeaders()
            .getLocation()
            .toString();
        final String id = location.substring(location.lastIndexOf('/') + 1);

        downstream.verify();

        client.get()
            .uri(SHIPMENTS_PATH + "/" + id)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath("$.tracking")
            .isEqualTo("Z-1");
    }

    /**
     * Test configuration binding every customized {@code RestClient.Builder} to one mock downstream
     * service.
     *
     * <p>
     * The framework builds its client from a fresh builder with its own per-service request factory,
     * and then applies every {@link RestClientCustomizer}; a customizer is therefore the one seam that
     * reaches that client, and it may be applied to more than one builder, so every bound server shares
     * one set of expectations.
     * </p>
     */
    @TestConfiguration(proxyBeanMethods = false)
    static class MockLogisticsConfig {

        /** The expectations every mock server bound by the customizer shares. */
        private final RequestExpectationManager expectations = new SimpleRequestExpectationManager();

        /**
         * Binds each customized builder to a mock server over the shared expectations.
         *
         * @return the customizer binding the mock downstream service.
         */
        @Bean
        RestClientCustomizer mockLogisticsCustomizer() {

            return builder -> MockRestServiceServer.bindTo(builder).build(expectations);
        }

        /**
         * Exposes a mock server over the shared expectations, the one the test sets and verifies
         * them through.
         *
         * @return the mock downstream server.
         */
        @Bean
        MockRestServiceServer mockServer() {

            return MockRestServiceServer.bindTo(RestClient.builder()).build(expectations);
        }
    }
}
