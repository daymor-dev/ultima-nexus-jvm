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

package dev.daymor.ultimanexus.jvm.example.spring.crud.federated;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import dev.daymor.ultimanexus.jvm.application.contract.security.ConnectedIdentity;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedAccountLinker;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedConnectOutcome;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedConnector;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedDisconnectOutcome;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedIdentity;
import dev.daymor.ultimanexus.jvm.application.contract.security.LinkedAccount;
import dev.daymor.ultimanexus.jvm.application.contract.security.Principal;

/**
 * Says which of this application's accounts an outside identity corresponds to.
 *
 * <p>
 * This is the only code federated sign-in requires, and it cannot be supplied
 * by the framework: a provider says who signed in, and only the application
 * knows whether it has an account for that person and what they may do. The
 * roles returned here are the ones {@code @Secured} matches.
 * </p>
 *
 * <p>
 * The example keys accounts on the provider's own subject rather than on the
 * email address, which is the correct choice generally: an address can be
 * re-assigned at most providers, so matching on one lets whoever later controls
 * it inherit the account.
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
     * Resolves an outside identity to a configured account, or to the account it
     * was connected to, refusing anyone unknown.
     *
     * @param  properties The configured accounts, keyed by provider-qualified
     *                    subject.
     * @param  connected  The identities connected to accounts after sign-in.
     * @return            The account link.
     */
    @Bean
    public FederatedAccountLinker federatedAccountLinker(
        final FederatedAccountProperties properties, final ConnectedIdentities connected) {

        final Map<String, List<String>> accounts = properties.accounts();

        return identity -> {

            final List<String> roles = accounts.get(identity.key());

            if (roles != null) {

                return LinkedAccount
                    .of(new Principal(identity.key(), nameOf(identity), Set.copyOf(roles), identity.claims()));
            }

            return connected.accountOf(identity.key())
                .flatMap(account -> Optional.ofNullable(accounts.get(account))
                    .map(accountRoles -> LinkedAccount
                        .of(new Principal(account, account, Set.copyOf(accountRoles), identity.claims()))))
                .orElse(null);
        };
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
    public FederatedConnector federatedConnector(final ConnectedIdentities connected) {

        return new FederatedConnector() {

            @Override
            public FederatedConnectOutcome connect(final String accountId, final FederatedIdentity identity) {

                return connected.connect(accountId, identity);
            }

            @Override
            public List<ConnectedIdentity> connected(final String accountId) {

                return connected.connected(accountId);
            }

            @Override
            public FederatedDisconnectOutcome disconnect(final String accountId, final String provider) {

                return connected.disconnect(accountId, provider);
            }
        };
    }

    private static String nameOf(final FederatedIdentity identity) {

        final String name = identity.name();

        if (name == null) {

            return identity.subject();
        }

        return name;
    }
}
