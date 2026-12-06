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

package dev.daymor.ultimanexus.jvm.example.spring.reactive.federated;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.federated.FederatedAccountClient;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.federated.FederatedBrokerClient;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.federated.FederatedSignInBrowser;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.federated.StubIdentityProvider;

/**
 * The application every broker-mode functional test drives: the real reactive
 * stack (WebFlux and R2DBC) in the {@code broker} profile, a real PostgreSQL
 * database and a stub OpenID Connect provider, with a fresh installed client
 * for each test.
 *
 * <p>
 * The broker tests extend this class rather than declaring their own
 * configuration, so they all run against one application: the configuration,
 * the provider and the dynamic properties are declared once, here, and the
 * test framework reuses the application it started for the first of them.
 * The provider is handed to that application too, which stops it when the
 * application itself is closed — not when the first test class finishes,
 * since the others still sign in through it.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("broker")
@Import({
    PostgresContainerTestConfig.class, FederatedBrokerFixture.StubProviderLifecycle.class
})
class FederatedBrokerFixture {

    /** The example's registration, pointed at the stub. */
    static final String GOOGLE = "google";

    /** The subject the example links to an account (see {@code application.properties}). */
    static final String LINKED_SUBJECT = "104397823409128374";

    /** The account the linked subject opens, as the token names it. */
    static final String LINKED_ACCOUNT = GOOGLE + ":" + LINKED_SUBJECT;

    /** The token claim naming the account. */
    static final String SUBJECT_CLAIM = "sub";

    /** The desktop client, as the {@code broker} profile registers it. */
    static final String DESKTOP = "desktop";

    /** Where the desktop client listens for this attempt. */
    static final String LOOPBACK_REDIRECT = "http://127.0.0.1:53817/callback";

    /** The directive forbidding any cache to keep a broker answer. */
    static final String NO_STORE = "no-store";

    /** The HTTP status of a served request. */
    static final int OK = 200;

    /** The HTTP status of an unauthenticated API call. */
    static final int UNAUTHORIZED = 401;

    /**
     * The broker's rate per minute in these tests: every journey runs from the loopback address against the one
     * shared application, so the tests as a whole need more than the default twenty — while a client guessing codes
     * still runs out.
     */
    static final int BROKER_RATE = 120;

    /** The provider every sign-in goes through. */
    static final StubIdentityProvider PROVIDER = StubIdentityProvider.start();

    /** The addresses the test's requests arrive from, trusted to name the caller in {@code X-Forwarded-For}. */
    private static final String LOOPBACK_PROXIES = "127.0.0.1,::1";

    /** The port the application listens on. */
    @LocalServerPort
    protected int port;

    /** The system browser the client opens, with no cookies. */
    protected FederatedSignInBrowser browser;

    /** The installed client, with a fresh verifier and {@code state}. */
    protected FederatedBrokerClient desktop;

    /** The same app using what its sign-in handed out. */
    protected FederatedAccountClient account;

    @DynamicPropertySource
    static void pointGoogleAtTheStub(final DynamicPropertyRegistry registry) {

        PROVIDER.registerAs(GOOGLE, registry);
        registry.add("ultima-nexus.security.federated.broker.rate-limit.limit", () -> BROKER_RATE + "/minute");
        registry.add("ultima-nexus.rate-limit.trusted-proxies", () -> LOOPBACK_PROXIES);
    }

    @BeforeEach
    void openFreshClient() {

        browser = new FederatedSignInBrowser(port);
        desktop = new FederatedBrokerClient(port, DESKTOP, LOOPBACK_REDIRECT);
        account = new FederatedAccountClient(port);
        PROVIDER.signsIn(LINKED_SUBJECT);
    }

    /**
     * Hands the stub provider to the shared application, whose shutdown then
     * closes it.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    @TestConfiguration(proxyBeanMethods = false)
    static final class StubProviderLifecycle {

        /**
         * The provider the dynamic properties point at, stopped through its
         * inferred {@code close} method when the application is closed.
         *
         * @return The running provider.
         */
        @Bean
        StubIdentityProvider stubIdentityProvider() {

            return PROVIDER;
        }
    }
}
