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

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.test.functional.spring.security.federated.FederatedBrokerClient;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End-to-end functional test for the broker-mode attempts the reactive stack
 * must refuse, against the same application as {@link FederatedBrokerFT}.
 *
 * <p>
 * The failure cases are the ones an attacker tries: a code redeemed without
 * the verifier, a code redeemed twice, a redirect URI nobody registered, a
 * code for someone the application has no account for, and a client guessing
 * codes faster than the broker's rate limit allows. A person declining at the
 * provider is refused too, and the client is told so.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FederatedBrokerRefusalsFT extends FederatedBrokerFixture {

    /** A subject the example has no account for. */
    private static final String UNKNOWN_SUBJECT = "555000111222333444";

    /** The HTTP status of a refused redemption or start. */
    private static final int BAD_REQUEST = 400;

    /** The HTTP status of a request past the broker's rate limit. */
    private static final int TOO_MANY_REQUESTS = 429;

    /** How many guesses the rate-limit test makes at most before giving up on a refusal. */
    private static final int GUESS_CEILING = 2 * BROKER_RATE;

    /**
     * Prefix of the forged caller addresses, in the RFC 5737 TEST-NET-3 range: reserved for documentation, so no
     * real caller owns an address built from it.
     */
    private static final String FORGED_PREFIX = "203.0.113.";

    /** The caller guessing codes, as the loopback proxy names it; counted apart from every other journey. */
    private static final String GUESSING_CLIENT = FORGED_PREFIX + 77;

    /** The proxy header naming the caller. */
    private static final String FORWARDED_FOR = "X-Forwarded-For";

    /** The header telling a refused client how long to wait. */
    private static final String RETRY_AFTER = "Retry-After";

    @Test
    void shouldRefuseCodeRedeemedWithoutItsVerifier() {

        final URI redirect = desktop.returnFromProvider(browser, GOOGLE);
        final String code = FederatedBrokerClient.parameter(redirect, FederatedBrokerClient.CODE_PARAMETER);
        final String otherVerifier = new FederatedBrokerClient(port, DESKTOP, LOOPBACK_REDIRECT).codeVerifier();

        assertThat(desktop.redeem(code, otherVerifier).status()).isEqualTo(BAD_REQUEST);
    }

    @Test
    void shouldSpendCodeWhenWrongVerifierWasPresented() {

        final URI redirect = desktop.returnFromProvider(browser, GOOGLE);
        final String code = FederatedBrokerClient.parameter(redirect, FederatedBrokerClient.CODE_PARAMETER);
        desktop.redeem(code, new FederatedBrokerClient(port, DESKTOP, LOOPBACK_REDIRECT).codeVerifier());

        assertThat(desktop.redeem(redirect).status()).isEqualTo(BAD_REQUEST);
    }

    @Test
    void shouldRefuseCodeRedeemedTwice() {

        final URI redirect = desktop.returnFromProvider(browser, GOOGLE);
        desktop.redeem(redirect);

        assertThat(desktop.redeem(redirect).status()).isEqualTo(BAD_REQUEST);
    }

    @Test
    void shouldRefuseRedemptionWhenNoAccountIsLinked() {

        PROVIDER.signsIn(UNKNOWN_SUBJECT);

        assertThat(desktop.redeem(desktop.returnFromProvider(browser, GOOGLE)).body()).contains("invalid_grant");
    }

    @Test
    void shouldTellClientWhenPersonDeclinesAtProvider() {

        PROVIDER.deniesConsent();

        assertThat(FederatedBrokerClient.parameter(desktop.returnFromProvider(browser, GOOGLE),
            FederatedBrokerClient.ERROR_PARAMETER)).isEqualTo("access_denied");
    }

    @Test
    void shouldRefuseStartWithoutRedirectingWhenRedirectIsNotRegistered() {

        final FederatedBrokerClient foreign = new FederatedBrokerClient(port, DESKTOP, "https://attacker.example/cb");

        assertThat(browser.navigate(foreign.startPath(GOOGLE)).status()).isEqualTo(BAD_REQUEST);
    }

    @Test
    void shouldRefuseClientGuessingCodesPastTheBrokerRateLimit() throws IOException, InterruptedException {

        try (HttpClient http = HttpClient.newHttpClient()) {

            int admitted = 0;
            HttpResponse<String> answer = redeemGuess(http);

            // The bucket refills continuously, so the refusal is looked for rather than expected at one exact
            // request: a slow run earns a token or two back while it guesses.
            while (answer.statusCode() != TOO_MANY_REQUESTS && admitted < GUESS_CEILING) {

                admitted++;
                answer = redeemGuess(http);
            }

            assertThat(answer.statusCode()).as("a client guessing codes was never refused")
                .isEqualTo(TOO_MANY_REQUESTS);
            assertThat(admitted).as("the client was refused before its allowance ran out")
                .isGreaterThanOrEqualTo(BROKER_RATE);
            assertThat(answer.headers().firstValue(RETRY_AFTER)).isPresent();
        }
    }

    /**
     * Redeems a made-up code, as a client guessing codes would.
     *
     * @param  http                 The client sending it.
     * @return                      The broker's answer.
     * @throws IOException          When the request cannot be sent.
     * @throws InterruptedException When the wait for the answer is interrupted.
     */
    private HttpResponse<String> redeemGuess(final HttpClient http) throws IOException, InterruptedException {

        final HttpRequest guess
            = HttpRequest.newBuilder(URI.create("http://localhost:" + port + FederatedBrokerClient.TOKEN_PATH))
                .header(FORWARDED_FOR, GUESSING_CLIENT)
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers
                    .ofString("grant_type=authorization_code&code=guess&code_verifier=guess&client_id=" + DESKTOP))
                .build();

        return http.send(guess, HttpResponse.BodyHandlers.ofString());
    }
}
