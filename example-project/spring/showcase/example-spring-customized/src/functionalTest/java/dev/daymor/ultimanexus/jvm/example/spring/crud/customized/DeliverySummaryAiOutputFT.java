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
 * Functional coverage of the database-free AI output adapter on the
 * {@link DeliverySummary} surface.
 *
 * <p>
 * {@code DeliverySummary} carries {@code @CallAi(model = "summarizer", prompt =
 * "Summarize in one sentence: {body}", into = "result")} with no JPA
 * persistence, so a REST {@code POST /summaries} drives the write and the
 * generated {@code DeliverySummaryOutputPort} fulfils the service's save output port
 * by calling the model through the vendor-neutral {@code AiCompletionPort} —
 * no repository. The application's {@link ExampleAiConfig} supplies a
 * deterministic {@code AiCompletionPort} stub, so the test asserts the
 * completion was written into {@code result}, with identity assigned in the
 * adapter, and no real model or network is involved.
 * </p>
 *
 * <p>
 * This stays hand-written rather than generated: the asserted value is the
 * application's own deterministic stub completion
 * ({@link ExampleAiConfig#STUB_COMPLETION}), which the generator cannot know.
 * The generated save suite already covers the write contract; only the
 * app-supplied completion value is proven here.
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
class DeliverySummaryAiOutputFT {

    /** HTTP base path for the generated controller. */
    private static final String SUMMARIES_PATH = "/api/delivery-summaries";

    /** Request body posting a single deliverySummary by its body text. */
    private static final String REQUEST_BODY = "{\"body\":\"a long article that needs summarizing\"}";

    /** The REST client driving the write. */
    @Autowired
    private RestTestClient client;

    @Test
    void shouldWriteModelResultWhenPosted() {

        client.post()
            .uri(SUMMARIES_PATH)
            .contentType(MediaType.APPLICATION_JSON)
            .body(REQUEST_BODY)
            .exchange()
            .expectStatus()
            .isCreated()
            .expectBody()
            .jsonPath("$.result")
            .isEqualTo(ExampleAiConfig.STUB_COMPLETION)
            .jsonPath("$.id")
            .exists();
    }
}
