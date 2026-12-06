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

package dev.daymor.ultimanexus.jvm.example.spring.crud.tenancy;

import java.util.Map;
import java.util.concurrent.TimeUnit;

import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.client.RestTestClient;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

/**
 * Functional proof that the tenant a write ran under is restored on the
 * asynchronous event-delivery thread.
 *
 * <p>
 * A {@link Note} created while the {@code acme} tenant is active
 * publishes an {@code @Events(async = true)} event delivered after
 * commit on the framework's event executor — a different thread from the
 * HTTP worker. {@link NoteTenantEventRecorder} reads the tenant context
 * on that delivery thread; this test asserts it observed {@code acme},
 * proving the tenant task decorator carried the request tenant onto the
 * executor thread. The delivery thread name also confirms the event ran
 * off-request, so the assertion is not satisfied by an inline call.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@Import(PostgresContainerTestConfig.class)
// The framework's filter chain is on by default and ends in anyRequest().authenticated().
// Nothing in this application is secured, so there is no rule for it to enforce and leaving it
// on would serve every endpoint behind a credential this test has none of.
@TestPropertySource(properties = "ultima-nexus.security.filter-chain.enabled=false")
@ActiveProfiles("test")
class NoteTenantEventFT {

    /** The HTTP base path for the generated note controller. */
    private static final String NOTES_PATH = "/api/notes";

    /** The tenant header the runtime resolves the active tenant from. */
    private static final String TENANT_HEADER = "X-Tenant-Id";

    /** The tenant the note is created under. */
    private static final String ACME = "acme";

    /** The executor thread-name prefix the async event delivery runs on. */
    private static final String EVENT_THREAD_PREFIX = "un-events-";

    /** Maximum wait for the async delivery. */
    private static final long TIMEOUT_SECONDS = 5L;

    /** The REST client bound to the running server. */
    @Autowired
    private RestTestClient restTestClient;

    /** The recorder capturing the tenant seen on the delivery thread. */
    @Autowired
    private NoteTenantEventRecorder recorder;

    @BeforeEach
    void resetRecorder() {

        recorder.reset();
    }

    @Test
    void shouldRestoreRequestTenantOnTheAsyncDeliveryThread() throws InterruptedException {

        restTestClient.post()
            .uri(NOTES_PATH)
            .header(TENANT_HEADER, ACME)
            .contentType(MediaType.APPLICATION_JSON)
            .body(Map.of("text", "tenant-aware note"))
            .exchange()
            .expectStatus()
            .isCreated();

        Assertions.assertThat(recorder.awaitNext(TIMEOUT_SECONDS, TimeUnit.SECONDS))
            .as("async note event delivered")
            .isTrue();
        Assertions.assertThat(recorder.deliveryThread())
            .as("delivered off the request thread")
            .startsWith(EVENT_THREAD_PREFIX);
        Assertions.assertThat(recorder.deliveredTenant())
            .as("request tenant restored on the delivery thread")
            .isEqualTo(ACME);
    }
}
