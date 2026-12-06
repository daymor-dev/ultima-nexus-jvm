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

package dev.daymor.ultimanexus.jvm.infrastructure.account;

import java.time.Clock;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.Flow;

import org.jspecify.annotations.Nullable;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.account.Account;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountDirectory;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountEventOrigin;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountEventType;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountEvents;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountStatus;
import dev.daymor.ultimanexus.jvm.application.contract.account.FederatedLinks;
import dev.daymor.ultimanexus.jvm.application.contract.account.LinkedProvider;
import dev.daymor.ultimanexus.jvm.application.contract.security.ConnectedIdentity;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedConnectOutcome;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedConnector;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedDisconnectOutcome;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedIdentity;
import dev.daymor.ultimanexus.jvm.application.contract.security.ReactiveFederatedConnector;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * The broker's connected-identity routes over the module's links: connect a provider to the signed-in account, list
 * the identities, and disconnect a provider.
 *
 * <p>
 * Connecting needs the signed-in account to be active and refuses an identity another account already holds, or a
 * provider the account already has; it never matches an address. Disconnecting applies the rule of
 * {@link FederatedLinks#unlink(UUID, String)}: an account keeps a password or a link to another provider. The broker
 * authenticates these routes with the bearer token only, so they ask for no recent sign-in; the account routes
 * ({@link LinkedProviders}) do.
 * </p>
 *
 * {@snippet :
 *
 * ReactiveFederatedConnector connector = new AccountFederatedConnector(directory, links, clock, events);
 * }
 *
 * @author Malcolm Rozé
 * @see    LinkedProviders
 * @since  0.9.0
 */
public final class AccountFederatedConnector implements ReactiveFederatedConnector {

    /** The directory of accounts. */
    private final AccountDirectory directory;

    /** The links. */
    private final FederatedLinks links;

    /** The audit hook. */
    private final AccountEventPublisher events;

    /**
     * Creates the connector.
     *
     * @param directory the directory of accounts.
     * @param links     the links.
     * @param clock     the clock.
     * @param events    the audit hook.
     */
    public AccountFederatedConnector(
        final AccountDirectory directory, final FederatedLinks links, final Clock clock, final AccountEvents events) {

        this.directory = Objects.requireNonNull(directory, "directory");
        this.links = Objects.requireNonNull(links, "links");
        this.events = new AccountEventPublisher(events, clock);
    }

    @Override
    public Flow.Publisher<FederatedConnectOutcome> connect(final String accountId, final FederatedIdentity identity) {

        final @Nullable UUID account = idOf(accountId);

        if (account == null) {

            return ReactorFlow.toFlow(Mono.just(FederatedConnectOutcome.REFUSED));
        }
        return ReactorFlow.toFlow(ReactorFlow.toMono(links.findAccount(identity.key()))
            .map(owner -> outcomeFor(account, owner))
            .switchIfEmpty(Mono.defer(() -> connectNew(account, identity))));
    }

    @Override
    public Flow.Publisher<ConnectedIdentity> connected(final String accountId) {

        final @Nullable UUID account = idOf(accountId);

        if (account == null) {

            return ReactorFlow.toFlow(Flux.empty());
        }
        return ReactorFlow.toFlow(ReactorFlow.toMono(links.detailsOf(account))
            .flatMapMany(Flux::fromIterable)
            .map(AccountFederatedConnector::identityOf));
    }

    @Override
    public Flow.Publisher<FederatedDisconnectOutcome> disconnect(final String accountId, final String provider) {

        final @Nullable UUID account = idOf(accountId);

        if (account == null) {

            return ReactorFlow.toFlow(Mono.just(FederatedDisconnectOutcome.NOT_CONNECTED));
        }
        return ReactorFlow.toFlow(ReactorFlow.toMono(links.unlink(account, provider)).flatMap(removed -> {

            if (removed) {

                events.publish(AccountEventType.FEDERATED_UNLINKED, account, AccountEventOrigin.OWNER);
                return Mono.just(FederatedDisconnectOutcome.DISCONNECTED);
            }
            return ReactorFlow.toMono(links.providersOf(account))
                .map(held -> held.contains(provider))
                .map(this::refusedOrAbsent);
        }));
    }

    /**
     * The same routes for the blocking stack.
     *
     * {@snippet :
     *
     * FederatedConnector blocking = connector.blocking();
     * }
     *
     * @return a connector that waits for each answer.
     */
    public FederatedConnector blocking() {

        return new FederatedConnector() {

            @Override
            public FederatedConnectOutcome connect(final String accountId, final FederatedIdentity identity) {

                return ReactorFlow.toMono(AccountFederatedConnector.this.connect(accountId, identity)).block();
            }

            @Override
            public List<ConnectedIdentity> connected(final String accountId) {

                return ReactorFlow.toFlux(AccountFederatedConnector.this.connected(accountId)).collectList().block();
            }

            @Override
            public FederatedDisconnectOutcome disconnect(final String accountId, final String provider) {

                return ReactorFlow.toMono(AccountFederatedConnector.this.disconnect(accountId, provider)).block();
            }
        };
    }

    private Mono<FederatedConnectOutcome> connectNew(final UUID account, final FederatedIdentity identity) {

        return ReactorFlow.toMono(links.providersOf(account))
            .map(held -> held.contains(identity.provider()))
            .filter(Boolean::booleanValue)
            .map(already -> FederatedConnectOutcome.TAKEN)
            .switchIfEmpty(Mono.defer(() -> ReactorFlow.toMono(directory.findById(account))
                .filter(AccountFederatedConnector::mayConnect)
                .flatMap(holder -> attach(holder, identity))
                .defaultIfEmpty(FederatedConnectOutcome.REFUSED)));
    }

    private Mono<FederatedConnectOutcome> attach(final Account account, final FederatedIdentity identity) {

        return ReactorFlow.toMono(links.link(account.id(), identity.provider(), identity.key())).map(made -> {

            if (!made) {

                return FederatedConnectOutcome.TAKEN;
            }
            events.publish(AccountEventType.FEDERATED_LINKED, account.id(), AccountEventOrigin.OWNER);
            return FederatedConnectOutcome.CONNECTED;
        });
    }

    private FederatedDisconnectOutcome refusedOrAbsent(final boolean linked) {

        if (linked) {

            return FederatedDisconnectOutcome.REFUSED;
        }
        return FederatedDisconnectOutcome.NOT_CONNECTED;
    }

    private static FederatedConnectOutcome outcomeFor(final UUID account, final UUID owner) {

        if (owner.equals(account)) {

            return FederatedConnectOutcome.CONNECTED;
        }
        return FederatedConnectOutcome.TAKEN;
    }

    private static boolean mayConnect(final Account account) {

        return account.status() == AccountStatus.ACTIVE;
    }

    private static ConnectedIdentity identityOf(final LinkedProvider link) {

        final String prefix = link.provider() + ":";
        String subject = link.key();

        if (subject.startsWith(prefix) && subject.length() > prefix.length()) {

            subject = subject.substring(prefix.length());
        }
        return new ConnectedIdentity(link.provider(), subject, null, link.linkedAt());
    }

    private static @Nullable UUID idOf(final String accountId) {

        try {

            return UUID.fromString(accountId);
        } catch (final IllegalArgumentException malformed) {

            return null;
        }
    }
}
