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

import java.net.HttpCookie;
import java.util.List;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The browser carrier: the refresh token only in an HttpOnly, Secure, SameSite=Strict cookie scoped to the account
 * routes, and the refusal of a browser call that is not from the page's own origin.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public interface BrowserJourneys extends AccountJourneyContext {

    @Test
    default void shouldKeepTheRefreshTokenOutOfTheBodyAndInAnHttpOnlyCookieForBrowser() {

        final String name = uniqueName();
        activate(name);
        final AccountApi browser = AccountApi.browser(port());

        final AccountAnswer signedIn = browser.signIn(name, PASSWORD);

        assertThat(signedIn.status()).isEqualTo(OK);
        assertThat(signedIn.has(REFRESH)).isFalse();
        assertThat(signedIn.body()).doesNotContain("refresh");
        final String cookie = signedIn.cookieHeader(REFRESH_COOKIE);
        assertThat(cookie).contains("HttpOnly", "Secure", "SameSite=Strict", "Path=" + AccountApi.DEFAULT_MOUNT);
        assertThat(cookie).doesNotContain("Domain=");
    }

    @Test
    default void shouldRefreshBrowserFromItsCookieAndExpireItWhenTheSessionEnds() {

        final String name = uniqueName();
        activate(name);
        final AccountApi browser = AccountApi.browser(port());
        browser.signIn(name, PASSWORD);
        final HttpCookie first = browser.cookie(REFRESH_COOKIE);

        final AccountAnswer renewed = browser.refresh(null);

        assertThat(renewed.status()).isEqualTo(OK);
        assertThat(renewed.has(REFRESH)).isFalse();
        assertThat(browser.cookie(REFRESH_COOKIE)).isNotNull();
        assertThat(browser.cookie(REFRESH_COOKIE).getValue()).isNotEqualTo(first.getValue());
        assertThat(browser.signOut(null).status()).isEqualTo(NO_CONTENT);
        assertThat(browser.cookie(REFRESH_COOKIE)).isNull();
        assertThat(browser.refresh(null).status()).isEqualTo(UNAUTHORIZED);
    }

    @Test
    default void shouldRefuseBrowserCallThatDoesNotComeFromTheSameOrigin() {

        final String name = uniqueName();
        activate(name);
        final String refreshToken = AccountApi.nativeClient(port()).signIn(name, PASSWORD).text(REFRESH);

        for (final String site: List.of(AccountApi.CROSS_SITE, "same-site", "none")) {

            final AccountApi page = AccountApi.withSite(port(), site);

            assertThat(page.signIn(name, PASSWORD).status()).isEqualTo(FORBIDDEN);
            assertThat(page.refresh(refreshToken).status()).isEqualTo(FORBIDDEN);
            assertThat(page.signOut(refreshToken).status()).isEqualTo(FORBIDDEN);
        }
        assertThat(AccountApi.nativeClient(port()).refresh(refreshToken).status()).isEqualTo(OK);
    }

    @Test
    default void shouldNotAcceptCookieFromCallThatSendsNoFetchMetadata() {

        final String name = uniqueName();
        activate(name);
        final AccountApi browser = AccountApi.browser(port());
        browser.signIn(name, PASSWORD);
        final String stolen = browser.cookie(REFRESH_COOKIE).getValue();

        final AccountAnswer replay = AccountApi.nativeClient(port()).refresh(null);

        assertThat(replay.status()).isEqualTo(UNAUTHORIZED);
        assertThat(stolen).isNotBlank();
    }
}
