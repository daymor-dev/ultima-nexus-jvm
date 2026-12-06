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

import java.io.IOException;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletResponse;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedDisconnectOutcome;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link FederatedBrokerConnectFilter}'s account routes: the
 * signed-in account's identities are listed as JSON that no cache keeps, each
 * removal outcome has its own status, and nobody who is not signed in reaches
 * either.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FederatedBrokerConnectFilterTest {

    /** Separates path segments, and the account from the provider in the probe's record. */
    private static final String SLASH = "/";

    /** Where the GitHub identity is removed. */
    private static final String DISCONNECT_GITHUB
        = FederatedBrokerPaths.CONNECTED + SLASH + FederatedLoginFixtures.GITHUB;

    /** The method listing reads with. */
    private static final String GET = "GET";

    /** The method removal uses. */
    private static final String DELETE = "DELETE";

    @AfterEach
    void signOut() {

        SecurityContextHolder.clearContext();
    }

    @Test
    void shouldListIdentitiesOfSignedInAccount() throws IOException, ServletException {

        signIn();

        final MockHttpServletResponse response
            = send(GET, FederatedBrokerPaths.CONNECTED, probe(FederatedDisconnectOutcome.DISCONNECTED));

        assertThat(response.getStatus()).isEqualTo(HttpServletResponse.SC_OK);
        assertThat(response.getContentAsString()).isEqualTo(FederatedConnectorProbe.CONNECTED_JSON);
    }

    @Test
    void shouldForbidCachingTheList() throws IOException, ServletException {

        signIn();

        assertThat(send(GET, FederatedBrokerPaths.CONNECTED, probe(FederatedDisconnectOutcome.DISCONNECTED))
            .getHeader(HttpHeaders.CACHE_CONTROL)).isEqualTo("no-store");
    }

    @Test
    void shouldRefuseListingWhenNobodyIsSignedIn() throws IOException, ServletException {

        assertThat(
            send(GET, FederatedBrokerPaths.CONNECTED, probe(FederatedDisconnectOutcome.DISCONNECTED)).getStatus())
            .isEqualTo(HttpServletResponse.SC_UNAUTHORIZED);
    }

    @Test
    void shouldAnswerNoContentWhenProviderIsDisconnected() throws IOException, ServletException {

        signIn();

        assertThat(send(DELETE, DISCONNECT_GITHUB, probe(FederatedDisconnectOutcome.DISCONNECTED)).getStatus())
            .isEqualTo(HttpServletResponse.SC_NO_CONTENT);
    }

    @Test
    void shouldAnswerNotFoundWhenProviderIsNotConnected() throws IOException, ServletException {

        signIn();

        assertThat(send(DELETE, DISCONNECT_GITHUB, probe(FederatedDisconnectOutcome.NOT_CONNECTED)).getStatus())
            .isEqualTo(HttpServletResponse.SC_NOT_FOUND);
    }

    @Test
    void shouldAnswerConflictWhenConnectorKeepsLastWayIn() throws IOException, ServletException {

        signIn();

        assertThat(send(DELETE, DISCONNECT_GITHUB, probe(FederatedDisconnectOutcome.REFUSED)).getStatus())
            .isEqualTo(HttpServletResponse.SC_CONFLICT);
    }

    @Test
    void shouldRemoveProviderNamedInPathFromSignedInAccount() throws IOException, ServletException {

        signIn();
        final FederatedConnectorProbe probe = probe(FederatedDisconnectOutcome.DISCONNECTED);

        send(DELETE, DISCONNECT_GITHUB, probe);

        assertThat(probe.disconnects())
            .containsExactly(FederatedLoginFixtures.ACCOUNT_ID + SLASH + FederatedLoginFixtures.GITHUB);
    }

    @Test
    void shouldRefuseRemovalWhenNobodyIsSignedIn() throws IOException, ServletException {

        final FederatedConnectorProbe probe = probe(FederatedDisconnectOutcome.DISCONNECTED);

        assertThat(send(DELETE, DISCONNECT_GITHUB, probe).getStatus()).isEqualTo(HttpServletResponse.SC_UNAUTHORIZED);
        assertThat(probe.disconnects()).isEmpty();
    }

    @Test
    void shouldPassOtherRequestsOn() throws IOException, ServletException {

        final MockHttpServletRequest request = new MockHttpServletRequest(GET, "/api/notes");
        final MockFilterChain chain = new MockFilterChain();

        new FederatedBrokerConnectFilter(broker(probe(FederatedDisconnectOutcome.DISCONNECTED))).doFilter(request,
            new MockHttpServletResponse(), chain);

        assertThat(chain.getRequest()).isSameAs(request);
    }

    /**
     * Signs the fixture account in, as the bearer token would.
     */
    private static void signIn() {

        SecurityContextHolder.getContext()
            .setAuthentication(
                new TestingAuthenticationToken(FederatedLoginFixtures.ACCOUNT_ID, "n/a", FederatedLoginFixtures.ROLE));
    }

    /**
     * Sends a request through the filter.
     *
     * @param  method           The HTTP method.
     * @param  path             The path.
     * @param  connector        The connector behind the broker.
     * @return                  The response.
     * @throws IOException      Propagated from the servlet API.
     * @throws ServletException Propagated from the servlet API.
     */
    private static
        MockHttpServletResponse send(final String method, final String path, final FederatedConnectorProbe connector)
            throws IOException, ServletException {

        final MockHttpServletResponse response = new MockHttpServletResponse();
        new FederatedBrokerConnectFilter(broker(connector)).doFilter(new MockHttpServletRequest(method, path), response,
            new MockFilterChain());

        return response;
    }

    /**
     * A probe connector answering removals with an outcome.
     *
     * @param  outcome What every removal answers.
     * @return         The probe.
     */
    private static FederatedConnectorProbe probe(final FederatedDisconnectOutcome outcome) {

        return new FederatedConnectorProbe(outcome);
    }

    /**
     * A broker over the connector; no code is issued in these tests.
     *
     * @param  connector The connector.
     * @return           The broker.
     */
    private static FederatedBroker broker(final FederatedConnectorProbe connector) {

        return new FederatedBroker(
            new InMemoryFederatedHandoffStore(FederatedBrokerFixtures.fixedClock(),
                InMemoryFederatedHandoffStore.DEFAULT_CAPACITY),
            identity -> FederatedLoginFixtures.LINKED_ACCOUNT, (account, handoff) -> null, connector,
            FederatedBrokerFixtures.CODE_LIFETIME, FederatedBrokerFixtures.fixedClock());
    }
}
