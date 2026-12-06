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
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.client.RestTestClient;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

/**
 * End-to-end functional test pinning the framework's opt-in
 * {@code SecurityFilterChain} on an anonymous request.
 *
 * <p>
 * Activates the {@code secured} Spring profile, which sets
 * {@code ultima-nexus.security.filter-chain.enabled=true} and
 * triggers the framework's
 * {@code SecurityFilterChainAutoConfig} to register a hardened
 * filter chain. With no authentication mechanism provided by the
 * application (no JWT, basic, session — the framework intentionally
 * leaves that to the application), the chain's
 * {@code anyRequest().authenticated()} rule rejects unauthenticated
 * requests with HTTP 401 Unauthorized.
 * </p>
 *
 * <p>
 * Per-field {@code @RestrictedField} masking and write-guards
 * (covered by {@code PayrollRestrictedFieldFT}) are orthogonal to
 * this boundary: this test verifies only the application-wide auth
 * gate.
 * </p>
 *
 * <p>
 * This stays hand-written: it is application-scoped — it boots the whole
 * application once under a dedicated {@code secured} profile
 * ({@code filter-chain.enabled=true}, security auto-config left in) that
 * this application authors, and asserts an app-wide fact (the hardened
 * filter chain rejects anonymous requests). It cannot be a per-entity
 * generated mixin on {@code {Entity}FT} — that runs the normal
 * {@code test} profile, and a secured profile would 401 every other test
 * on the class — and this tier's application class is hand-written, so
 * there is no generated application-scoped anchor to host it.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@Import(PostgresContainerTestConfig.class)
@ActiveProfiles("secured")
class PayrollAnonymousAuthFT {

    /** HTTP base path for the generated controller. */
    private static final String PAYROLLS_PATH = "/api/payrolls";

    /** The injected web client. */
    @Autowired
    private RestTestClient client;

    @Test
    void shouldRejectAnonymousRequestWithUnauthorized() {

        client.get()
            .uri(PAYROLLS_PATH + "/00000000-0000-0000-0000-000000000000")
            .exchange()
            .expectStatus()
            .isUnauthorized();
    }
}
