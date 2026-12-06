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

import java.net.URI;

import org.assertj.core.api.InstanceOfAssertFactories;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.test.functional.spring.security.federated.FederatedBrokerClient;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End-to-end functional test for broker-mode sign-in over the real reactive
 * stack (WebFlux and R2DBC), a real PostgreSQL database and a stub OpenID
 * Connect provider — the flow an installed client (desktop, phone, single-page
 * app) drives.
 *
 * <p>
 * The client opens the start address in a browser, the browser goes through
 * the provider and back, and the application sends it on to the client's
 * redirect URI with a one-time code instead of signing the browser in. The
 * client redeems the code with its PKCE verifier and receives a signed bearer
 * token naming the linked account. The {@code broker} profile also switches
 * anti-forgery protection on, which the redemption — a cookie-less form post
 * proved by its code and verifier — must not be asked for.
 * </p>
 *
 * <p>
 * The attempts the broker refuses are covered by
 * {@link FederatedBrokerRefusalsFT}, and the identities a signed-in client
 * connects to its account by {@link FederatedBrokerIdentitiesFT}.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FederatedBrokerFT extends FederatedBrokerFixture {

    /** The single-page app, a browser client of the {@code broker} profile. */
    private static final String WEB = "web";

    /** Where the single-page app is developed, registered exactly. */
    private static final String DEVELOPMENT_REDIRECT = "http://localhost:8081/oauth2-callback.html";

    /** The generated, {@code @Secured} collection the client calls once signed in. */
    private static final String NOTES = "/api/notes";

    /** The cookie the chain reads a browser client's token from. */
    private static final String TOKEN_COOKIE = "access_token";

    @Test
    void shouldSendBrowserToClientWithItsStateWhenProviderSignsIn() {

        final URI redirect = desktop.returnFromProvider(browser, GOOGLE);

        assertThat(FederatedBrokerClient.parameter(redirect, FederatedBrokerClient.STATE_PARAMETER))
            .isEqualTo(desktop.sentState());
    }

    @Test
    void shouldOpenSecuredApiWithTokenWhenCodeIsRedeemedWithVerifier() {

        final FederatedBrokerClient.Redemption redeemed = desktop.redeem(desktop.returnFromProvider(browser, GOOGLE));

        assertThat(account.fetchWithToken(NOTES, redeemed.accessToken())).isEqualTo(OK);
    }

    @Test
    void shouldHandBrowserClientItsCodeOnExactLocalhostRedirect() {

        final FederatedBrokerClient web = new FederatedBrokerClient(port, WEB, DEVELOPMENT_REDIRECT);

        final FederatedBrokerClient.Redemption redeemed = web.redeem(web.returnFromProvider(browser, GOOGLE));

        assertThat(account.fetchWithToken(NOTES, redeemed.accessToken())).isEqualTo(OK);
    }

    @Test
    void shouldSetBrowserClientsTokenCookieThatOpensTheSecuredApi() {

        final FederatedBrokerClient web = new FederatedBrokerClient(port, WEB, DEVELOPMENT_REDIRECT);

        final FederatedBrokerClient.Redemption redeemed = web.redeem(web.returnFromProvider(browser, GOOGLE));
        final String cookie = redeemed.cookieHeader(TOKEN_COOKIE);

        // Attribute names are case-insensitive (RFC 6265, section 5.2): Tomcat writes HttpOnly, Reactor Netty HTTPOnly.
        assertThat(cookie).startsWith(TOKEN_COOKIE + "=" + redeemed.accessToken() + ";")
            .containsIgnoringCase("HttpOnly")
            .contains("Secure")
            .contains("SameSite=Strict");
        assertThat(account.fetchWithCookie(NOTES, cookie)).isEqualTo(OK);
    }

    @Test
    void shouldSetNoCookieForNativeClient() {

        final FederatedBrokerClient.Redemption redeemed = desktop.redeem(desktop.returnFromProvider(browser, GOOGLE));

        assertThat(redeemed.setCookies()).isEmpty();
    }

    @Test
    void shouldNameTokenAfterLinkedAccount() {

        final FederatedBrokerClient.Redemption redeemed = desktop.redeem(desktop.returnFromProvider(browser, GOOGLE));

        assertThat(redeemed.claim(SUBJECT_CLAIM)).isEqualTo(LINKED_ACCOUNT);
    }

    @Test
    void shouldForbidCachingTheTokenResponse() {

        final FederatedBrokerClient.Redemption redeemed = desktop.redeem(desktop.returnFromProvider(browser, GOOGLE));

        // Every answer of the endpoint forbids caching, a refusal included: the status is pinned too, or
        // this would pass while no redemption succeeds at all.
        assertThat(redeemed).returns(OK, FederatedBrokerClient.Redemption::status)
            .extracting(FederatedBrokerClient.Redemption::cacheControl, InstanceOfAssertFactories.STRING)
            .contains(NO_STORE);
    }

    @Test
    void shouldLeaveBrowserSignedOutAfterHandingOff() {

        desktop.returnFromProvider(browser, GOOGLE);

        assertThat(browser.fetch(NOTES).status()).isEqualTo(UNAUTHORIZED);
    }

    @Test
    void shouldRedeemCodeSentToMobileAppScheme() {

        final FederatedBrokerClient mobile = new FederatedBrokerClient(port, "mobile", "com.example.notes:/callback");

        assertThat(mobile.redeem(mobile.returnFromProvider(browser, GOOGLE)).status()).isEqualTo(OK);
    }
}
