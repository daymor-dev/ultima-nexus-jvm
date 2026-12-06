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
 * Functional coverage of the database-free HTTP output adapter on the
 * {@link Invoice} surface.
 *
 * <p>
 * {@code Invoice} carries {@code @CallHttp(service = "billing", path = "/invoices")}
 * with no JPA persistence, so a REST {@code POST /invoices} drives the write and the
 * generated {@code InvoiceOutputPort} fulfils the service's save output port by calling
 * the downstream {@code billing} service through the vendor-neutral {@code HttpClientPort}
 * — no repository. A {@link MockRestServiceServer} bound through a {@link RestClientCustomizer}
 * stands in for the downstream service: it asserts the adapter issued a {@code POST} to the
 * configured base URL plus {@code /invoices} and returns a created response. Binding through a
 * customizer is the supported way to reach the framework's client, because the framework applies
 * every customizer last, after its own per-service request factory. This proves the
 * entity's write reaches the outside world over HTTP, with identity assigned in the adapter,
 * without a database.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = "ultima-nexus.http.services.billing.base-url=https://billing.internal")
@AutoConfigureRestTestClient
@Import({
    PostgresContainerTestConfig.class, InvoiceHttpClientOutputFT.MockBillingConfig.class,
    AuthenticatedFtTestConfig.class
})
@ActiveProfiles("test")
class InvoiceHttpClientOutputFT {

    /** HTTP base path for the generated controller. */
    private static final String INVOICES_PATH = "/api/invoices";

    /** The downstream billing service endpoint the adapter calls. */
    private static final String BILLING_ENDPOINT = "https://billing.internal/invoices";

    /** Request body posting a single invoice by its amount. */
    private static final String REQUEST_BODY = "{\"amount\":\"100.00\"}";

    /** The REST client driving the write. */
    @Autowired
    private RestTestClient client;

    /** The mock downstream server whose expectations every customized RestClient shares. */
    @Autowired
    private MockRestServiceServer downstream;

    @Test
    void shouldCallDownstreamServiceWithoutPersistingWhenPosted() {

        downstream.expect(requestTo(BILLING_ENDPOINT))
            .andExpect(method(HttpMethod.POST))
            .andRespond(withCreatedEntity(null));

        client.post()
            .uri(INVOICES_PATH)
            .contentType(MediaType.APPLICATION_JSON)
            .body(REQUEST_BODY)
            .exchange()
            .expectStatus()
            .isCreated();

        downstream.verify();
    }

    /**
     * Test configuration binding every customized {@code RestClient.Builder} to one mock downstream
     * server.
     *
     * <p>
     * The framework builds a client of its own for each configured service, with that service's
     * timeouts, and then applies every {@link RestClientCustomizer}; a customizer is therefore the
     * one hook that reaches the adapter's client. Replacing the {@code RestClient.Builder} bean
     * instead would not: the framework does not derive its clients from that bean, so its own
     * request factory would still send the call to the real host. Each customized builder gets a
     * mock server of its own, and all of them share one expectation manager, so the expectations
     * set on {@link #downstreamServer()} hold whichever builder the adapter's call goes through.
     * </p>
     */
    @TestConfiguration(proxyBeanMethods = false)
    static class MockBillingConfig {

        /** The expectations every mock server bound by the customizer shares. */
        private final RequestExpectationManager expectations = new SimpleRequestExpectationManager();

        /**
         * Binds each customized builder to a mock server over the shared expectations.
         *
         * @return the customizer binding the mock downstream service.
         */
        @Bean
        RestClientCustomizer mockBillingCustomizer() {

            return builder -> MockRestServiceServer.bindTo(builder).build(expectations);
        }

        /**
         * Exposes a mock server over the shared expectations, the one the test sets and verifies
         * them through.
         *
         * @return the mock downstream server.
         */
        @Bean
        MockRestServiceServer downstreamServer() {

            return MockRestServiceServer.bindTo(RestClient.builder()).build(expectations);
        }
    }
}
