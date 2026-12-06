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

import java.security.Principal;
import java.util.concurrent.atomic.AtomicBoolean;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedDisconnectOutcome;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ReactiveFederatedBrokerConnectWebFilter}'s account
 * routes — the peer of {@link FederatedBrokerConnectFilterTest}, over a
 * blocking connector run through the offloading adapter.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveFederatedBrokerConnectWebFilterTest {

    /** Separates path segments, and the account from the provider in the probe's record. */
    private static final String SLASH = "/";

    /** Where the GitHub identity is removed. */
    private static final String DISCONNECT_GITHUB
        = FederatedBrokerPaths.CONNECTED + SLASH + FederatedLoginFixtures.GITHUB;

    @Test
    void shouldListIdentitiesOfSignedInAccount() {

        final MockServerWebExchange exchange = MockServerWebExchange.from(connectedRequest());

        filter(exchange, true, probe(FederatedDisconnectOutcome.DISCONNECTED));

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(exchange.getResponse().getBodyAsString().block()).isEqualTo(FederatedConnectorProbe.CONNECTED_JSON);
    }

    @Test
    void shouldForbidCachingTheList() {

        final MockServerWebExchange exchange = MockServerWebExchange.from(connectedRequest());

        filter(exchange, true, probe(FederatedDisconnectOutcome.DISCONNECTED));

        assertThat(exchange.getResponse().getHeaders().getFirst(HttpHeaders.CACHE_CONTROL)).isEqualTo("no-store");
    }

    @Test
    void shouldRefuseListingWhenNobodyIsSignedIn() {

        final MockServerWebExchange exchange = MockServerWebExchange.from(connectedRequest());

        filter(exchange, false, probe(FederatedDisconnectOutcome.DISCONNECTED));

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void shouldAnswerNoContentWhenProviderIsDisconnected() {

        assertThat(disconnectAnswer(probe(FederatedDisconnectOutcome.DISCONNECTED))).isEqualTo(HttpStatus.NO_CONTENT);
    }

    @Test
    void shouldAnswerNotFoundWhenProviderIsNotConnected() {

        assertThat(disconnectAnswer(probe(FederatedDisconnectOutcome.NOT_CONNECTED))).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void shouldAnswerConflictWhenConnectorKeepsLastWayIn() {

        assertThat(disconnectAnswer(probe(FederatedDisconnectOutcome.REFUSED))).isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void shouldRemoveProviderNamedInPathFromSignedInAccount() {

        final FederatedConnectorProbe probe = probe(FederatedDisconnectOutcome.DISCONNECTED);

        disconnectAnswer(probe);

        assertThat(probe.disconnects())
            .containsExactly(FederatedLoginFixtures.ACCOUNT_ID + SLASH + FederatedLoginFixtures.GITHUB);
    }

    @Test
    void shouldPassOtherRequestsOn() {

        final AtomicBoolean passed = new AtomicBoolean();
        final MockServerWebExchange exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/api/notes"));

        new ReactiveFederatedBrokerConnectWebFilter(broker(probe(FederatedDisconnectOutcome.DISCONNECTED)))
            .filter(exchange, next -> Mono.fromRunnable(() -> passed.set(true)))
            .block();

        assertThat(passed).isTrue();
    }

    /**
     * Removes the GitHub identity from the signed-in account.
     *
     * @param  connector The connector behind the broker.
     * @return           The status answered.
     */
    private static @Nullable HttpStatusCode disconnectAnswer(final FederatedConnectorProbe connector) {

        final MockServerWebExchange exchange
            = MockServerWebExchange.from(MockServerHttpRequest.delete(DISCONNECT_GITHUB));
        filter(exchange, true, connector);

        return exchange.getResponse().getStatusCode();
    }

    /**
     * A request listing the attached identities.
     *
     * @return The request.
     */
    private static MockServerHttpRequest connectedRequest() {

        return MockServerHttpRequest.get(FederatedBrokerPaths.CONNECTED).build();
    }

    /**
     * Sends an exchange through the filter.
     *
     * @param exchange  The exchange, whose response the test reads.
     * @param signedIn  Whether the fixture account is signed in.
     * @param connector The connector behind the broker.
     */
    private static void filter(
        final MockServerWebExchange exchange, final boolean signedIn, final FederatedConnectorProbe connector) {

        final ServerWebExchange presented;

        if (signedIn) {

            presented = exchange.mutate()
                .principal(Mono.<Principal>just(new TestingAuthenticationToken(FederatedLoginFixtures.ACCOUNT_ID, "n/a",
                    FederatedLoginFixtures.ROLE)))
                .build();
        } else {

            presented = exchange;
        }
        new ReactiveFederatedBrokerConnectWebFilter(broker(connector)).filter(presented, next -> Mono.empty()).block();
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
     * A broker over the blocking connector, run off the calling thread.
     *
     * @param  connector The connector.
     * @return           The broker.
     */
    private static ReactiveFederatedBroker broker(final FederatedConnectorProbe connector) {

        return new ReactiveFederatedBroker(
            ReactiveFederatedOffloading.store(new InMemoryFederatedHandoffStore(FederatedBrokerFixtures.fixedClock(),
                InMemoryFederatedHandoffStore.DEFAULT_CAPACITY)),
            identity -> ReactorFlow.toFlow(Mono.empty()), (account, handoff) -> ReactorFlow.toFlow(Mono.empty()),
            ReactiveFederatedOffloading.connector(connector), FederatedBrokerFixtures.CODE_LIFETIME,
            FederatedBrokerFixtures.fixedClock());
    }
}
