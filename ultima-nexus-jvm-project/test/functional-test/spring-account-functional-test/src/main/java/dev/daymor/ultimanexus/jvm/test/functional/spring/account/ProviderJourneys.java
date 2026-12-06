/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.jvm.test.functional.spring.account;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The providers an account signs in with: the list with its keys and dates, the removal after a recent sign-in, and
 * what the removal refuses.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public interface ProviderJourneys extends AccountJourneyContext {

    /** The path of the provider of the first entry. */
    String FIRST_PROVIDER = "$.providers[0].provider";

    /** The status of a missing link. */
    int NOT_FOUND = 404;

    /** A provider. */
    String GOOGLE = "google";

    /** Another provider. */
    String GITHUB = "github";

    /**
     * Links an identity at a provider to the account of a username, the way a federated sign-in would have.
     *
     * @param username the account's username.
     * @param provider the provider's name.
     * @param key      the identity's key, unique per identity.
     */
    void linkProvider(String username, String provider, String key);

    @Test
    default void shouldListLinkedIdentitiesWithKeyDateAndRemovability() {

        final String name = uniqueName();
        activate(name);
        linkProvider(name, GOOGLE, GOOGLE + ":" + name);
        final AccountApi api = AccountApi.nativeClient(port());
        final String access = api.signIn(name, PASSWORD).text(ACCESS);

        final AccountAnswer listed = api.providers(access);

        assertThat(listed.status()).isEqualTo(OK);
        assertThat(listed.text(FIRST_PROVIDER)).isEqualTo(GOOGLE);
        assertThat(listed.text("$.providers[0].key")).isEqualTo(GOOGLE + ":" + name);
        assertThat(listed.text("$.providers[0].linkedAt")).isNotBlank();
        assertThat(listed.body()).contains("\"removable\":true");
        assertThat(api.providers("not-a-token").status()).isEqualTo(UNAUTHORIZED);
    }

    @Test
    default void shouldRemoveProviderAfterRecentSignInAndSignInStillWorks() {

        final String name = uniqueName();
        activate(name);
        linkProvider(name, GOOGLE, GOOGLE + ":" + name);
        linkProvider(name, GITHUB, GITHUB + ":" + name);
        final AccountApi api = AccountApi.nativeClient(port());
        final String access = api.signIn(name, PASSWORD).text(ACCESS);

        assertThat(api.removeProvider(access, GOOGLE).status()).isEqualTo(NO_CONTENT);

        final AccountAnswer listed = api.providers(access);
        assertThat(listed.text(FIRST_PROVIDER)).isEqualTo(GITHUB);
        assertThat(listed.has("$.providers[1]")).isFalse();
        assertThat(api.signIn(name, PASSWORD).status()).isEqualTo(OK);
    }

    @Test
    default void shouldAskForRecentSignInBeforeRemovingProvider() throws InterruptedException {

        final String name = uniqueName();
        activate(name);
        linkProvider(name, GOOGLE, GOOGLE + ":" + name);
        final AccountApi api = AccountApi.nativeClient(port());
        final AccountAnswer pair = api.signIn(name, PASSWORD);

        Thread.sleep(stepUpWindow().plus(STALE_MARGIN).toMillis());
        final AccountAnswer refreshed = api.refresh(pair.text(REFRESH));
        final AccountAnswer stale = api.removeProvider(refreshed.text(ACCESS), GOOGLE);

        assertThat(stale.status()).isEqualTo(UNAUTHORIZED);
        assertThat(stale.header("WWW-Authenticate")).contains("insufficient_user_authentication");
        assertThat(api.providers(refreshed.text(ACCESS)).text(FIRST_PROVIDER)).isEqualTo(GOOGLE);

        final AccountAnswer fresh = api.reauthenticate(refreshed.text(ACCESS), PASSWORD);
        assertThat(api.removeProvider(fresh.text(ACCESS), GOOGLE).status()).isEqualTo(NO_CONTENT);
    }

    @Test
    default void shouldAnswerNotFoundForProviderTheAccountDoesNotHave() {

        final String name = uniqueName();
        activate(name);
        final AccountApi api = AccountApi.nativeClient(port());
        final String access = api.signIn(name, PASSWORD).text(ACCESS);

        final AccountAnswer absent = api.removeProvider(access, GITHUB);

        assertThat(absent.status()).isEqualTo(NOT_FOUND);
        assertThat(absent.text("$.title")).isEqualTo("provider_not_linked");
    }

    @Test
    default void shouldNeverRemoveOrShowTheProviderOfAnotherAccount() {

        final String owner = uniqueName();
        final String other = uniqueName();
        activate(owner);
        activate(other);
        linkProvider(owner, GITHUB, GITHUB + ":" + owner);
        final AccountApi api = AccountApi.nativeClient(port());
        final String access = api.signIn(other, PASSWORD).text(ACCESS);

        assertThat(api.removeProvider(access, GITHUB).status()).isEqualTo(NOT_FOUND);
        assertThat(api.providers(access).has("$.providers[0]")).isFalse();
        final String ownerAccess = api.signIn(owner, PASSWORD).text(ACCESS);
        assertThat(api.providers(ownerAccess).text(FIRST_PROVIDER)).isEqualTo(GITHUB);
    }

    @Test
    default void shouldRefuseCrossSiteRemovalOfProvider() {

        final String name = uniqueName();
        activate(name);
        linkProvider(name, GOOGLE, GOOGLE + ":" + name);
        final String access = AccountApi.nativeClient(port()).signIn(name, PASSWORD).text(ACCESS);

        final AccountAnswer refused = AccountApi.withSite(port(), AccountApi.CROSS_SITE).removeProvider(access, GOOGLE);

        assertThat(refused.status()).isEqualTo(FORBIDDEN);
        assertThat(AccountApi.nativeClient(port()).providers(access).text(FIRST_PROVIDER)).isEqualTo(GOOGLE);
    }
}
