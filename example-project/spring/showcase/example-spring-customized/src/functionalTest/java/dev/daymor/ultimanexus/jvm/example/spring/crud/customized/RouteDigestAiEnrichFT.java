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
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.client.RestTestClient;

import dev.daymor.ultimanexus.jvm.example.spring.crud.customized.security.AuthenticatedFtTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

/**
 * Functional coverage of the store-keeping AI enrichment on the {@link RouteDigest}
 * surface.
 *
 * <p>
 * {@code RouteDigest} carries {@code @PersistJpa} <em>and</em> {@code @CallAi(model =
 * "summarizer", prompt = "Summarize in one sentence: {body}", into =
 * "deliverySummary")}, so a REST {@code POST /route-digests} persists the entity through its
 * JPA store and the generated {@code RouteDigestService} enriches the persisted row
 * by calling the model through the vendor-neutral {@code AiCompletionPort} and
 * re-saving the completion into {@code deliverySummary} in the same transaction. The
 * application's {@code ExampleAiConfig} supplies a deterministic stub, so the
 * test asserts the create response carries the model-derived {@code deliverySummary} and
 * that a follow-up {@code GET} reads the same persisted row back — proving the
 * store is kept and the AI enrichment ran around the persisted write.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@Import({
    PostgresContainerTestConfig.class, AuthenticatedFtTestConfig.class
})
@ActiveProfiles("test")
class RouteDigestAiEnrichFT {

    /** HTTP base path for the generated controller. */
    private static final String ROUTE_DIGESTS_PATH = "/api/route-digests";

    /** Request body posting a single routeDigest by its body text. */
    private static final String REQUEST_BODY = "{\"body\":\"a long article that needs summarizing\"}";

    /** The body text posted, asserted on the persisted read. */
    private static final String BODY_TEXT = "a long article that needs summarizing";

    /** JSON path to the AI-enriched deliverySummary field. */
    private static final String DELIVERY_SUMMARY_PATH = "$.deliverySummary";

    /** The REST client driving the writes and reads. */
    @Autowired
    private RestTestClient client;

    @Test
    void shouldPersistAndEnrichWhenPosted() {

        final String location = client.post()
            .uri(ROUTE_DIGESTS_PATH)
            .contentType(MediaType.APPLICATION_JSON)
            .body(REQUEST_BODY)
            .exchange()
            .expectStatus()
            .isCreated()
            .expectBody()
            .jsonPath(DELIVERY_SUMMARY_PATH)
            .isEqualTo(ExampleAiConfig.STUB_COMPLETION)
            .returnResult()
            .getResponseHeaders()
            .getLocation()
            .toString();
        final String id = location.substring(location.lastIndexOf('/') + 1);

        client.get()
            .uri(ROUTE_DIGESTS_PATH + "/" + id)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath("$.body")
            .isEqualTo(BODY_TEXT)
            .jsonPath(DELIVERY_SUMMARY_PATH)
            .isEqualTo(ExampleAiConfig.STUB_COMPLETION);
    }
}
