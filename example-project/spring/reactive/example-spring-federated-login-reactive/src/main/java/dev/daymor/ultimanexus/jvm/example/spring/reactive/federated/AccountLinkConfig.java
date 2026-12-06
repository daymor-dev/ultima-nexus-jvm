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

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Flow;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.security.ConnectedIdentity;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedConnectOutcome;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedDisconnectOutcome;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedIdentity;
import dev.daymor.ultimanexus.jvm.application.contract.security.LinkedAccount;
import dev.daymor.ultimanexus.jvm.application.contract.security.Principal;
import dev.daymor.ultimanexus.jvm.application.contract.security.ReactiveFederatedAccountLinker;
import dev.daymor.ultimanexus.jvm.application.contract.security.ReactiveFederatedConnector;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Says which of this application's accounts an outside identity corresponds
 * to, without blocking the event loop the provider callback runs on.
 *
 * <p>
 * This is the only code federated sign-in requires, and it cannot be supplied
 * by the framework: a provider says who signed in, and only the application
 * knows whether it has an account for that person and what they may do. The
 * roles answered here are the ones {@code @Secured} matches.
 * </p>
 *
 * <p>
 * The link answers with a publisher, so a real application reads its accounts
 * over R2DBC here. Completing empty refuses the sign-in.
 * </p>
 *
 * {@snippet :
 *
 * // example.federated.accounts.[google:104397823409128374] = ADMIN,USER
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(FederatedAccountProperties.class)
public class AccountLinkConfig {

    /**
     * Resolves an outside identity to a configured account, refusing anyone
     * unknown.
     *
     * <p>
     * Refusal is the default on purpose. A provider authenticating someone
     * successfully says nothing about whether this application wants them, and
     * answering a principal with no roles would let an unknown person past
     * {@code authenticated()} and reach anything no role check covers.
     * </p>
     *
     * <p>
     * An identity a signed-in person connected to their account opens that
     * account, with its roles.
     * </p>
     *
     * @param  properties The configured accounts, keyed by provider-qualified
     *                    subject.
     * @param  connected  The identities connected to accounts after sign-in.
     * @return            The non-blocking account link.
     */
    @Bean
    public ReactiveFederatedAccountLinker federatedAccountLinker(
        final FederatedAccountProperties properties, final ConnectedIdentities connected) {

        final Map<String, List<String>> accounts = properties.accounts();

        return identity -> ReactorFlow.toFlow(Mono.justOrEmpty(accounts.get(identity.key()))
            .map(roles -> principalOf(identity, roles))
            .switchIfEmpty(Mono.justOrEmpty(connected.accountOf(identity.key()))
                .flatMap(account -> Mono.justOrEmpty(accounts.get(account))
                    .map(roles -> new Principal(account, account, Set.copyOf(roles), identity.claims()))))
            .map(LinkedAccount::of));
    }

    /**
     * The identities connected to accounts after sign-in.
     *
     * @param  properties The configured accounts.
     * @return            The in-memory store.
     */
    @Bean
    public ConnectedIdentities connectedIdentities(final FederatedAccountProperties properties) {

        return new ConnectedIdentities(properties.accounts());
    }

    /**
     * Connects a provider identity to the account a signed-in person already
     * has, through the broker's {@code intent=connect} round trip, and lists
     * and removes the identities that open it.
     *
     * @param  connected The identities connected to accounts.
     * @return           The connector.
     */
    @Bean
    public ReactiveFederatedConnector federatedConnector(final ConnectedIdentities connected) {

        return new ReactiveFederatedConnector() {

            @Override
            public Flow.Publisher<FederatedConnectOutcome> connect(
                final String accountId, final FederatedIdentity identity) {

                return ReactorFlow.toFlow(Mono.fromCallable(() -> connected.connect(accountId, identity)));
            }

            @Override
            public Flow.Publisher<ConnectedIdentity> connected(final String accountId) {

                return ReactorFlow.toFlow(Flux.defer(() -> Flux.fromIterable(connected.connected(accountId))));
            }

            @Override
            public
                Flow.Publisher<FederatedDisconnectOutcome> disconnect(final String accountId, final String provider) {

                return ReactorFlow.toFlow(Mono.fromCallable(() -> connected.disconnect(accountId, provider)));
            }
        };
    }

    /**
     * The principal a linked identity signs in as.
     *
     * @param  identity The identity the provider asserted.
     * @param  roles    The roles the linked account carries.
     * @return          The principal, named by its provider-qualified key.
     */
    private static Principal principalOf(final FederatedIdentity identity, final List<String> roles) {

        final String name;

        if (identity.name() == null) {

            name = identity.subject();
        } else {

            name = identity.name();
        }

        return new Principal(identity.key(), name, Set.copyOf(roles), identity.claims());
    }
}
