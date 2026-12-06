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

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.test.functional.spring.security.federated.FederatedAccountClient;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.federated.FederatedBrokerClient;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.federated.FederatedSignInBrowser;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End-to-end functional test for the provider identities a broker-mode client
 * connects to its account over the reactive stack, against the same application
 * as {@link FederatedBrokerFT}.
 *
 * <p>
 * A signed-in client connects a second identity at the provider, which then
 * opens the same account; lists the identities its account can be opened
 * with; and removes one again — never the account's own, its way in. An
 * identity that already opens an account of its own cannot be connected to
 * another.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FederatedBrokerIdentitiesFT extends FederatedBrokerFixture {

    /** A second person at the same provider, connected to the linked account. */
    private static final String SECOND_SUBJECT = "777000888999000111";

    /** A third person at the same provider, connected and then removed again. */
    private static final String THIRD_SUBJECT = "333000444555000666";

    /** A provider the linked account has no identity at. */
    private static final String GITHUB = "github";

    /** A connection or a removal that took. */
    private static final int NO_CONTENT = 204;

    /** A removal of a provider the account has no identity at. */
    private static final int NOT_FOUND = 404;

    /** A connection refused because the identity opens another account, or a removal of the last way in. */
    private static final int CONFLICT = 409;

    @Test
    void shouldOpenSameAccountThroughProviderIdentityConnectedToIt() {

        final String accessToken = desktop.redeem(desktop.returnFromProvider(browser, GOOGLE)).accessToken();
        PROVIDER.signsIn(SECOND_SUBJECT);
        final FederatedBrokerClient connecting = new FederatedBrokerClient(port, DESKTOP, LOOPBACK_REDIRECT);

        final int connected = connecting
            .connect(connecting.returnFromProviderToConnect(new FederatedSignInBrowser(port), GOOGLE), accessToken);
        final FederatedBrokerClient later = new FederatedBrokerClient(port, DESKTOP, LOOPBACK_REDIRECT);
        final FederatedBrokerClient.Redemption redeemed
            = later.redeem(later.returnFromProvider(new FederatedSignInBrowser(port), GOOGLE));

        assertThat(connected).isEqualTo(NO_CONTENT);
        assertThat(redeemed.claim(SUBJECT_CLAIM)).as("the connected identity opens the account it was connected to")
            .isEqualTo(LINKED_ACCOUNT);
    }

    @Test
    void shouldRefuseConnectingIdentityThatAlreadyOpensAnAccount() {

        final String accessToken = desktop.redeem(desktop.returnFromProvider(browser, GOOGLE)).accessToken();
        final FederatedBrokerClient connecting = new FederatedBrokerClient(port, DESKTOP, LOOPBACK_REDIRECT);

        // The provider still signs in the linked subject, whose identity is already an account of its own.
        assertThat(connecting.connect(connecting.returnFromProviderToConnect(new FederatedSignInBrowser(port), GOOGLE),
            accessToken)).isEqualTo(CONFLICT);
    }

    @Test
    void shouldListConfiguredProviderToSignedOutClient() {

        final FederatedAccountClient.Answer listed = account.providers();

        assertThat(listed.status()).isEqualTo(OK);
        assertThat(listed.body()).isEqualTo("{\"providers\":[\"google\"]}");
        assertThat(listed.cacheControl()).contains(NO_STORE);
    }

    @Test
    void shouldListConnectedIdentityThenRemoveItAgain() {

        final String accessToken = desktop.redeem(desktop.returnFromProvider(browser, GOOGLE)).accessToken();
        PROVIDER.signsIn(THIRD_SUBJECT);
        final FederatedBrokerClient connecting = new FederatedBrokerClient(port, DESKTOP, LOOPBACK_REDIRECT);
        connecting.connect(connecting.returnFromProviderToConnect(new FederatedSignInBrowser(port), GOOGLE),
            accessToken);

        final String before = account.connected(accessToken).body();
        final int removed = account.disconnect(GOOGLE, accessToken).status();
        final String after = account.connected(accessToken).body();

        assertThat(before).as("the configured identity comes first, then the connected one")
            .startsWith("{\"connected\":[{\"provider\":\"google\",\"subject\":\"" + LINKED_SUBJECT + "\"}")
            .contains("\"subject\":\"" + THIRD_SUBJECT + "\"");
        assertThat(removed).isEqualTo(NO_CONTENT);
        assertThat(after).doesNotContain(THIRD_SUBJECT).contains(LINKED_SUBJECT);
    }

    @Test
    void shouldKeepIdentityAccountIsConfiguredUnder() {

        final String accessToken = desktop.redeem(desktop.returnFromProvider(browser, GOOGLE)).accessToken();
        account.disconnect(GOOGLE, accessToken);

        // Nothing connected is left at the provider: only the account's own identity, its way in.
        assertThat(account.disconnect(GOOGLE, accessToken).status()).isEqualTo(CONFLICT);
    }

    @Test
    void shouldAnswerNotFoundWhenRemovingProviderAccountHasNoIdentityAt() {

        final String accessToken = desktop.redeem(desktop.returnFromProvider(browser, GOOGLE)).accessToken();

        assertThat(account.disconnect(GITHUB, accessToken).status()).isEqualTo(NOT_FOUND);
    }

    @Test
    void shouldRefuseConnectedListWithoutToken() {

        assertThat(account.fetchWithToken(FederatedAccountClient.CONNECTED_PATH, "not-a-token"))
            .isEqualTo(UNAUTHORIZED);
    }
}
