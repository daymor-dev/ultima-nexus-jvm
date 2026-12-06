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

package dev.daymor.ultimanexus.jvm.infrastructure.frontend.htmx;

import java.util.Locale;
import java.util.Map;

import jakarta.servlet.http.Cookie;

import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import dev.daymor.ultimanexus.jvm.application.contract.ui.UiAppearance;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiColorScheme;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiLocaleSource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the appearance advice, the cookie it reads, and the endpoint that writes it.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class HtmxAppearanceAdviceTest {

    /** A token no version of this enum has ever written. */
    private static final String UNKNOWN_TOKEN = "solarized";

    /** The token the always-dark choice is carried as. */
    private static final String DARK_TOKEN = "dark";

    /** The scheme a dark-preferring device-following default resolves to. */
    private static final String DARK_FIRST_SCHEME = "dark light";

    /** A resolver answering the enum's own English, standing in for an application's bundle. */
    private static final UiLocaleSource LOCALES = () -> Locale.JAPAN;

    private static HtmxAppearanceAdvice advice(final UiColorScheme applicationScheme) {

        return new HtmxAppearanceAdvice(applicationScheme, LOCALES, (key, fallback) -> fallback);
    }

    private static MockHttpServletRequest requestWith(final String appearanceToken) {

        final MockHttpServletRequest request = new MockHttpServletRequest();

        if (appearanceToken != null) {

            request.setCookies(new Cookie(CookieAppearanceSource.COOKIE_NAME, appearanceToken));
        }

        return request;
    }

    @Test
    void shouldFollowTheApplicationDefaultWhenNobodyHasChosen() {

        final MockHttpServletRequest request = requestWith(null);

        assertThat(advice(UiColorScheme.LIGHT_DARK).appearance(request)).isEqualTo(UiAppearance.SYSTEM.token());
        assertThat(advice(UiColorScheme.LIGHT_DARK).colorScheme(request)).isEqualTo("light dark");
        assertThat(advice(UiColorScheme.DARK_LIGHT).colorScheme(request)).isEqualTo(DARK_FIRST_SCHEME);
    }

    @Test
    void shouldOverrideTheApplicationDefaultWhenSomebodyHasChosen() {

        final MockHttpServletRequest dark = requestWith(UiAppearance.DARK.token());

        assertThat(advice(UiColorScheme.LIGHT_DARK).appearance(dark)).isEqualTo(DARK_TOKEN);
        assertThat(advice(UiColorScheme.LIGHT_DARK).colorScheme(dark)).isEqualTo(DARK_TOKEN);
    }

    // The meta tag is read by the browser before any stylesheet loads, so it must carry the
    // RESOLVED scheme. The attribute carries the CHOICE, which is what the stylesheet narrows on.
    @Test
    void shouldCarryTheChoiceInTheAttributeAndTheResolutionInTheMetaTag() {

        final MockHttpServletRequest system = requestWith(UiAppearance.SYSTEM.token());
        final HtmxAppearanceAdvice advice = advice(UiColorScheme.DARK_LIGHT);

        assertThat(advice.appearance(system)).isEqualTo("system");
        assertThat(advice.colorScheme(system)).isEqualTo(DARK_FIRST_SCHEME);
    }

    @Test
    void shouldFollowTheDeviceWhenTheStoredCookieIsNotUnderstood() {

        final MockHttpServletRequest request = requestWith(UNKNOWN_TOKEN);

        assertThat(advice(UiColorScheme.LIGHT_DARK).appearance(request)).isEqualTo(UiAppearance.SYSTEM.token());
    }

    @Test
    void shouldNameEveryAppearanceAndOfferFollowingTheDeviceFirst() {

        final HtmxAppearanceAdvice advice = advice(UiColorScheme.LIGHT_DARK);
        final Map<UiAppearance, String> names = advice.appearanceNames();

        assertThat(advice.appearanceOptions()).containsExactly(UiAppearance.SYSTEM, UiAppearance.LIGHT,
            UiAppearance.DARK);
        assertThat(names).containsEntry(UiAppearance.SYSTEM, "System")
            .containsEntry(UiAppearance.LIGHT, "Light")
            .containsEntry(UiAppearance.DARK, "Dark");
        assertThat(advice.appearanceLabel()).isEqualTo("Appearance");
    }

    // The document's lang is what assistive technology picks its pronunciation from, so a page whose
    // words are translated while its lang still says English is read aloud in the wrong accent.
    @Test
    void shouldTellTheDocumentWhichLanguageItIsWrittenIn() {

        assertThat(advice(UiColorScheme.LIGHT_DARK).language()).isEqualTo("ja-JP");
    }

    @Test
    void shouldStoreTheChoiceSoItOutlivesTheSessionThatMadeIt() {

        final MockHttpServletRequest request = requestWith(null);
        final MockHttpServletResponse response = new MockHttpServletResponse();

        CookieAppearanceSource.store(request, response, UiAppearance.DARK);
        final Cookie stored = response.getCookie(CookieAppearanceSource.COOKIE_NAME);

        assertThat(stored).isNotNull();
        assertThat(stored.getValue()).isEqualTo(DARK_TOKEN);
        assertThat(stored.getPath()).isEqualTo("/");
        assertThat(stored.getMaxAge()).isPositive();
        assertThat(stored.getAttribute("SameSite")).isEqualTo("Lax");
    }

    // Readable by the page's own script, so the switch does not need a round trip. Sound for a
    // preference and never for a credential: a script that reads it learns nothing worth having.
    @Test
    void shouldLeaveTheChoiceReadableByThePageAndSecureOnlyOverHttps() {

        final MockHttpServletRequest insecure = requestWith(null);
        final MockHttpServletResponse response = new MockHttpServletResponse();

        CookieAppearanceSource.store(insecure, response, UiAppearance.LIGHT);

        assertThat(response.getCookie(CookieAppearanceSource.COOKIE_NAME).isHttpOnly()).isFalse();
        assertThat(response.getCookie(CookieAppearanceSource.COOKIE_NAME).getSecure()).isFalse();

        final MockHttpServletRequest secure = requestWith(null);
        secure.setSecure(true);
        final MockHttpServletResponse secureResponse = new MockHttpServletResponse();

        CookieAppearanceSource.store(secure, secureResponse, UiAppearance.LIGHT);

        assertThat(secureResponse.getCookie(CookieAppearanceSource.COOKIE_NAME).getSecure()).isTrue();
    }

    // A fragment swap cannot reach the document element or the meta tag, and the browser draws the
    // scrollbars itself -- so the page has to be redrawn rather than patched.
    @Test
    void shouldAskTheBrowserToRedrawRatherThanSwapOneFragment() {

        final MockHttpServletRequest request = requestWith(null);
        final MockHttpServletResponse response = new MockHttpServletResponse();

        final ResponseEntity<Void> answer
            = new HtmxAppearanceController().chooseAppearance(DARK_TOKEN, request, response);

        assertThat(answer.getHeaders().getFirst("HX-Refresh")).isEqualTo("true");
        assertThat(response.getCookie(CookieAppearanceSource.COOKIE_NAME).getValue()).isEqualTo(DARK_TOKEN);
    }

    @Test
    void shouldRecordFollowingTheDeviceRatherThanFailWhenTheValueIsNotUnderstood() {

        final MockHttpServletRequest request = requestWith(null);
        final MockHttpServletResponse response = new MockHttpServletResponse();

        new HtmxAppearanceController().chooseAppearance(UNKNOWN_TOKEN, request, response);

        assertThat(response.getCookie(CookieAppearanceSource.COOKIE_NAME).getValue())
            .isEqualTo(UiAppearance.SYSTEM.token());
    }
}
