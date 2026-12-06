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

package dev.daymor.ultimanexus.jvm.configuration.spring.security.filterchain;

import java.util.Set;

import jakarta.servlet.http.HttpServletResponse;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2ErrorCodes;

import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedHandoff;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedHandoffStore;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link FederatedBrokerLoginHandler}: the provider callback
 * ends in a redirect to the client, and in nothing else.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FederatedBrokerLoginHandlerTest {

    /** The handler, over an in-memory store and the {@code google} registration. */
    private final FederatedBrokerLoginHandler handler = new FederatedBrokerLoginHandler(
        new FederatedBroker(
            new InMemoryFederatedHandoffStore(FederatedBrokerFixtures.fixedClock(),
                InMemoryFederatedHandoffStore.DEFAULT_CAPACITY),
            identity -> FederatedLoginFixtures.LINKED_ACCOUNT, (account, handoff) -> null, null,
            FederatedBrokerFixtures.CODE_LIFETIME, FederatedBrokerFixtures.fixedClock()),
        new InMemoryClientRegistrationRepository(FederatedLoginFixtures.googleRegistration()));

    @Test
    void shouldSendBrowserToClientWithCodeAndStateWhenProviderSignsIn() {

        final MockHttpServletResponse response = new MockHttpServletResponse();

        handler.onAuthenticationSuccess(callbackCarryingPending(), response, googleSignIn());

        assertThat(response.getHeader(HttpHeaders.LOCATION))
            .startsWith(FederatedBrokerFixtures.LOOPBACK_REDIRECT + "?code=")
            .endsWith("&state=" + FederatedBrokerFixtures.STATE);
    }

    @Test
    void shouldEndBrowserSessionWhenHandingOff() {

        final MockHttpServletRequest callback = callbackCarryingPending();
        final MockHttpSession session = (MockHttpSession) callback.getSession();

        handler.onAuthenticationSuccess(callback, new MockHttpServletResponse(), googleSignIn());

        assertThat(session.isInvalid()).isTrue();
    }

    @Test
    void shouldRefuseCallbackNoClientIsWaitingFor() {

        final MockHttpServletResponse response = new MockHttpServletResponse();

        handler.onAuthenticationSuccess(new MockHttpServletRequest(), response, googleSignIn());

        assertThat(response.getStatus()).isEqualTo(HttpServletResponse.SC_BAD_REQUEST);
    }

    @Test
    void shouldTellClientWhenPersonDeclined() {

        final MockHttpServletResponse response = new MockHttpServletResponse();

        handler.onAuthenticationFailure(callbackCarryingPending(), response,
            new OAuth2AuthenticationException(OAuth2ErrorCodes.ACCESS_DENIED));

        assertThat(response.getHeader(HttpHeaders.LOCATION)).isEqualTo(
            FederatedBrokerFixtures.LOOPBACK_REDIRECT + "?error=access_denied&state=" + FederatedBrokerFixtures.STATE);
    }

    @Test
    void shouldTellClientServerErrorWhenHandOffFails() {

        final FederatedBrokerLoginHandler failing = new FederatedBrokerLoginHandler(
            new FederatedBroker(new RefusingStore(), identity -> FederatedLoginFixtures.LINKED_ACCOUNT,
                (account, handoff) -> null, null, FederatedBrokerFixtures.CODE_LIFETIME,
                FederatedBrokerFixtures.fixedClock()),
            new InMemoryClientRegistrationRepository(FederatedLoginFixtures.googleRegistration()));
        final MockHttpServletResponse response = new MockHttpServletResponse();

        failing.onAuthenticationSuccess(callbackCarryingPending(), response, googleSignIn());

        // The client waits on its redirect URI; an error page would leave it waiting until it gave up.
        assertThat(response.getHeader(HttpHeaders.LOCATION)).isEqualTo(
            FederatedBrokerFixtures.LOOPBACK_REDIRECT + "?error=server_error&state=" + FederatedBrokerFixtures.STATE);
    }

    /**
     * A provider callback in the session of a browser a client sent.
     *
     * @return The request.
     */
    private static MockHttpServletRequest callbackCarryingPending() {

        final MockHttpServletRequest callback = new MockHttpServletRequest();
        callback.getSession()
            .setAttribute(FederatedBrokerRequest.SESSION_ATTRIBUTE, FederatedBrokerFixtures.desktopRequest());

        return callback;
    }

    /**
     * What Spring Security hands the handler after a Google sign-in.
     *
     * @return The authentication.
     */
    private static OAuth2AuthenticationToken googleSignIn() {

        return new OAuth2AuthenticationToken(FederatedLoginFixtures.googleUser(), Set.of(),
            FederatedLoginFixtures.GOOGLE);
    }

    /**
     * A hand-off store that is full, as the in-memory one reports it.
     */
    private static final class RefusingStore implements FederatedHandoffStore {

        @Override
        public void save(final String codeHash, final FederatedHandoff handoff) {

            throw new IllegalStateException("The hand-off store is full.");
        }

        @Override
        public @Nullable FederatedHandoff take(final String codeHash) {

            return null;
        }
    }
}
