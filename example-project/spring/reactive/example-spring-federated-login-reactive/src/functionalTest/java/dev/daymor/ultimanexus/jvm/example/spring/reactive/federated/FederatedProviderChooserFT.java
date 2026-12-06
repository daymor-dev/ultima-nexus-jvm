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

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.federated.BrowserResponse;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.federated.FederatedSignInBrowser;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.federated.StubIdentityProvider;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End-to-end functional test for a reactive application offering several
 * providers.
 *
 * <p>
 * With one provider a browser is sent straight to it; with several it is sent
 * to Spring Security's generated sign-in page, which must list every provider
 * and start a sign-in through whichever is chosen. A second registration,
 * {@code partner}, is added next to the example's {@code google}; both point
 * at the same stub provider, so the same person arrives through each — and is
 * linked only through the one the application has an account for, because an
 * account is keyed on the provider and its subject together.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({
    PostgresContainerTestConfig.class, PrincipalProbeController.class
})
class FederatedProviderChooserFT {

    /** The example's own registration. */
    private static final String GOOGLE = "google";

    /** A second registration, with no account linked through it. */
    private static final String PARTNER = "partner";

    /** The subject the example links to an account through {@code google}. */
    private static final String LINKED_SUBJECT = "104397823409128374";

    /** Where the provider chooser is served. */
    private static final String CHOOSER = "/login";

    /** The provider every sign-in goes through. */
    private static final StubIdentityProvider PROVIDER = StubIdentityProvider.start();

    /** The port the application listens on. */
    @LocalServerPort
    private int port;

    /** A browser with no cookies, fresh for each test. */
    private FederatedSignInBrowser browser;

    @DynamicPropertySource
    static void registerTwoProviders(final DynamicPropertyRegistry registry) {

        PROVIDER.registerAs(GOOGLE, registry);
        PROVIDER.registerAs(PARTNER, registry);
    }

    @AfterAll
    static void stopProvider() {

        PROVIDER.close();
    }

    @BeforeEach
    void openFreshBrowser() {

        browser = new FederatedSignInBrowser(port);
        PROVIDER.signsIn(LINKED_SUBJECT);
    }

    @Test
    void shouldSendBrowserToChooserWhenSeveralProvidersAreConfigured() {

        final BrowserResponse toSignIn = browser.navigate("/api/notes");

        assertThat(toSignIn.redirectTarget().getPath()).isEqualTo(CHOOSER);
    }

    @Test
    void shouldOfferEveryConfiguredProviderOnTheChooser() {

        final BrowserResponse chooser = browser.navigate(CHOOSER);

        assertThat(chooser.body()).contains(FederatedSignInBrowser.AUTHORIZATION_PATH + GOOGLE,
            FederatedSignInBrowser.AUTHORIZATION_PATH + PARTNER);
    }

    @Test
    void shouldSignInThroughTheProviderChosen() {

        browser.signInThrough(GOOGLE);

        final BrowserResponse principal = browser.fetch("/api/principal-probe");

        assertThat(principal.body()).isEqualTo(GOOGLE + ":" + LINKED_SUBJECT);
    }

    @Test
    void shouldRefuseSamePersonThroughProviderWithNoLinkedAccount() {

        final BrowserResponse afterCallback = browser.signInThrough(PARTNER);

        assertThat(afterCallback.redirectTarget().toString()).endsWith(CHOOSER + "?error");
    }
}
