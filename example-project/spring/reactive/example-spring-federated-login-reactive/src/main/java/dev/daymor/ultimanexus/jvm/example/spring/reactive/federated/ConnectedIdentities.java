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

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

import dev.daymor.ultimanexus.jvm.application.contract.security.ConnectedIdentity;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedConnectOutcome;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedDisconnectOutcome;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedIdentity;

/**
 * The provider identities people connected to the accounts they already had.
 *
 * <p>
 * Kept in memory because this example has no account table; a real application
 * stores the link beside its accounts, with a unique key on the identity. The
 * rules are the ones that matter: an identity opens at most one account, so a
 * connection is refused when the identity already opens one — configured or
 * connected; and the identity an account is configured under is its way in,
 * listed first and never removed.
 * </p>
 *
 * {@snippet :
 *
 * FederatedConnectOutcome outcome = connected.connect("google:104397823409128374", identity);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public class ConnectedIdentities {

    /** Separates the provider from the subject in an identity key. */
    private static final char KEY_SEPARATOR = ':';

    /** The identities connected to accounts, by identity key. */
    private final Map<String, Connection> connections = new ConcurrentHashMap<>();

    /** Numbers connections in the order they were made. */
    private final AtomicLong sequence = new AtomicLong();

    /** The accounts configured for this example, by identity key. */
    private final Map<String, ?> configured;

    /**
     * Creates the store over the configured accounts.
     *
     * @param configuredAccounts the accounts configured for this example, by
     *                           identity key.
     */
    public ConnectedIdentities(final Map<String, ?> configuredAccounts) {

        this.configured = Map.copyOf(configuredAccounts);
    }

    /**
     * Connects an identity to an account, unless it already opens one.
     *
     * {@snippet :
     *
     * FederatedConnectOutcome outcome = connected.connect(accountId, identity);
     * }
     *
     * @param  accountId the signed-in account.
     * @param  identity  who the provider vouched for.
     * @return           {@code CONNECTED}, or {@code TAKEN} when the identity
     *                   already opens an account.
     */
    public FederatedConnectOutcome connect(final String accountId, final FederatedIdentity identity) {

        final Connection connection = new Connection(accountId,
            new ConnectedIdentity(identity.provider(), identity.subject(), identity.email(), Instant.now()),
            sequence.incrementAndGet());

        if (configured.containsKey(identity.key()) || connections.putIfAbsent(identity.key(), connection) != null) {

            return FederatedConnectOutcome.TAKEN;
        }

        return FederatedConnectOutcome.CONNECTED;
    }

    /**
     * The identities that open an account: the one it is configured under,
     * then those connected to it, oldest first.
     *
     * {@snippet :
     *
     * List<ConnectedIdentity> identities = connected.connected("google:104397823409128374");
     * }
     *
     * @param  accountId the signed-in account.
     * @return           its identities.
     */
    public List<ConnectedIdentity> connected(final String accountId) {

        final List<ConnectedIdentity> identities = new ArrayList<>();
        configuredIdentity(accountId).ifPresent(identities::add);
        connections.values()
            .stream()
            .filter(connection -> connection.accountId().equals(accountId))
            .sorted(Comparator.comparingLong(Connection::order))
            .map(Connection::identity)
            .forEach(identities::add);

        return List.copyOf(identities);
    }

    /**
     * Removes every identity connected to an account at a provider.
     *
     * {@snippet :
     *
     * FederatedDisconnectOutcome outcome = connected.disconnect(accountId, "google");
     * }
     *
     * @param  accountId the signed-in account.
     * @param  provider  the provider's registration id.
     * @return           {@code DISCONNECTED}; {@code REFUSED} when the only
     *                   identity there is the one the account is configured
     *                   under; {@code NOT_CONNECTED} otherwise.
     */
    public FederatedDisconnectOutcome disconnect(final String accountId, final String provider) {

        final boolean removed = connections.values()
            .removeIf(connection -> connection.accountId().equals(accountId)
                && connection.identity().provider().equals(provider));

        if (removed) {

            return FederatedDisconnectOutcome.DISCONNECTED;
        }

        if (configuredIdentity(accountId).filter(identity -> identity.provider().equals(provider)).isPresent()) {

            return FederatedDisconnectOutcome.REFUSED;
        }

        return FederatedDisconnectOutcome.NOT_CONNECTED;
    }

    /**
     * The account an identity was connected to.
     *
     * {@snippet :
     *
     * Optional<String> account = connected.accountOf("google:555000111222333444");
     * }
     *
     * @param  identityKey the identity's {@code provider:subject} key.
     * @return             the account, or empty when the identity was never
     *                     connected.
     */
    public Optional<String> accountOf(final String identityKey) {

        return Optional.ofNullable(connections.get(identityKey)).map(Connection::accountId);
    }

    /**
     * The identity an account is configured under.
     *
     * @param  accountId the account, named by its identity key.
     * @return           the identity, or empty for an account that is not
     *                   configured.
     */
    private Optional<ConnectedIdentity> configuredIdentity(final String accountId) {

        final int separator = accountId.indexOf(KEY_SEPARATOR);

        if (!configured.containsKey(accountId) || separator <= 0) {

            return Optional.empty();
        }

        return Optional.of(
            new ConnectedIdentity(accountId.substring(0, separator), accountId.substring(separator + 1), null, null));
    }

    /**
     * One identity connected to an account.
     *
     * @param accountId the account it opens.
     * @param identity  the identity, as it is listed.
     * @param order     when it was made, relative to the others.
     */
    private record Connection(String accountId, ConnectedIdentity identity, long order) {}
}
