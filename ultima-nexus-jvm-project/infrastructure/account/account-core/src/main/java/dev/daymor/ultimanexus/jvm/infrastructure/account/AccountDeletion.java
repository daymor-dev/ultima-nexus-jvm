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

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Flow;

import lombok.AccessLevel;
import lombok.Getter;
import org.jspecify.annotations.Nullable;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.account.AccountDeletionRefusedException;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountDirectory;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountErasure;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountEventType;
import dev.daymor.ultimanexus.jvm.application.contract.account.FederatedLinks;
import dev.daymor.ultimanexus.jvm.application.contract.account.OneTimeTokens;
import dev.daymor.ultimanexus.jvm.application.contract.account.RefreshTokens;
import dev.daymor.ultimanexus.jvm.application.contract.account.SignInSessions;
import dev.daymor.ultimanexus.jvm.application.contract.account.SignInStates;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Deletes an account and everything held about it, in one transaction.
 *
 * <p>
 * The owner must prove who they are again (the current password, or a sign-in recent enough); that happens first and
 * outside the transaction, so a wrong password counts towards the backoff whatever follows. Then, in one
 * {@linkplain AccountTransaction transaction}: the account is locked (and every other deletion waits for this one),
 * the application's {@link dev.daymor.ultimanexus.jvm.application.contract.account.AccountDeletionListener#beforeDelete
 * guards} may refuse, the {@link dev.daymor.ultimanexus.jvm.application.contract.account.AccountErasure
 * erasures} remove the rows the application owns, the module removes its own (refresh tokens, sign-in records, the
 * sign-in state, one-time codes, federated links), the account row goes, and the
 * {@link dev.daymor.ultimanexus.jvm.application.contract.account.AccountDeletionListener#afterDelete after hooks} clean
 * up. A refusal or a failure anywhere rolls all of it
 * back: the account stays, and its sessions stay signed in. The cached session generation is forgotten, and the
 * audit event published with the account identifier only, after the commit.
 * </p>
 *
 * {@snippet :
 *
 * Publishers.await(deletion.delete(accountId, claims, currentPassword));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class AccountDeletion {

    /** The directory of accounts. */
    private final AccountDirectory directory;

    /** The stores of codes and links. */
    private final Leftovers leftovers;

    /** The proof a sensitive action asks for. */
    private final SensitiveAction sensitive;

    /** The application's erasures. */
    private final List<AccountErasure> erasures;

    /** The application's guards and after hooks. */
    private final DeletionHooks hooks;

    /** The transaction around the deletion. */
    private final AccountTransaction transaction;

    /** Forgets the cached session generation. */
    private final SessionGenerationCheck generations;

    /** The audit hook. */
    private final AccountEventPublisher events;

    /**
     * Creates the deletion.
     *
     * @param directory     the directory of accounts.
     * @param leftovers     the stores of what hangs off the account.
     * @param proof         the services that prove the owner's presence.
     * @param participation what the application contributes: erasures, guards and the transaction.
     * @param generations   forgets the cached session generation.
     * @param support       the clock and the audit hook, with the other shared services.
     */
    public AccountDeletion(
        final AccountDirectory directory, final Leftovers leftovers, final Proof proof,
        final AccountDeletionParticipation participation, final SessionGenerationCheck generations,
        final FlowSupport support) {

        this.directory = Objects.requireNonNull(directory, "directory");
        this.leftovers = Objects.requireNonNull(leftovers, "leftovers");
        this.sensitive = new SensitiveAction(directory, proof.getSignIn(), proof.getStepUp());
        this.erasures = participation.erasures();
        this.hooks = new DeletionHooks(participation.listeners());
        this.transaction = participation.transaction();
        this.generations = Objects.requireNonNull(generations, "generations");
        this.events = new AccountEventPublisher(support.getEvents(), support.getClock());
    }

    /**
     * Deletes the account after the owner proved who they are.
     *
     * {@snippet :
     *
     * Flow.Publisher<Void> gone = deletion.delete(accountId, claims, null);
     * }
     *
     * @param  accountId       the signed-in account.
     * @param  claims          the claims of its access token.
     * @param  currentPassword the password in force, or {@code null} to rely on a recent sign-in.
     * @return                 a publisher completing once everything about the account is gone, or failing with an
     *                         {@link AccountDeletionRefusedException} when a guard refused, after which nothing has
     *                         changed.
     */
    public Flow.Publisher<Void> delete(
        final UUID accountId, final Map<String, Object> claims, final @Nullable String currentPassword) {

        final Mono<Void> committed
            = Mono.defer(() -> ReactorFlow.toMono(transaction.required(ReactorFlow.toFlow(inside(accountId)))));

        return ReactorFlow
            .toFlow(sensitive.prove(accountId, claims, currentPassword).then(committed).doOnSuccess(deleted -> {

                generations.forget(accountId);
                events.publish(AccountEventType.ACCOUNT_DELETED, accountId);
            })
                .doOnError(AccountDeletionRefusedException.class,
                    refused -> events.publish(AccountEventType.ACCOUNT_DELETION_REFUSED, accountId))
                .then());
    }

    private Mono<Void> inside(final UUID accountId) {

        return Lazily.mono(() -> directory.lockForDeletion(accountId))
            .map(Optional::of)
            .defaultIfEmpty(Optional.empty())
            .flatMap(locked -> hooks.before(locked)
                .thenMany(Flux.fromIterable(erasures).concatMap(erasure -> Lazily.mono(() -> erasure.erase(accountId))))
                .then(Lazily.mono(() -> leftovers.getTokens().deleteAllOf(accountId)))
                .then(Lazily.mono(() -> leftovers.getSessions().deleteAllOf(accountId)))
                .then(Lazily.mono(() -> leftovers.getStates().deleteOf(accountId)))
                .then(Lazily.mono(() -> leftovers.getCodes().deleteAllOf(accountId)))
                .then(Lazily.mono(() -> leftovers.getLinks().deleteAllOf(accountId)))
                .then(Lazily.mono(() -> directory.delete(accountId)))
                .then(hooks.after(locked)));
    }

    /**
     * The stores of what hangs off an account besides its sessions.
     *
     * {@snippet :
     *
     * AccountDeletion.Leftovers leftovers = new AccountDeletion.Leftovers(oneTimeTokens, links);
     * }
     */
    public static final class Leftovers {

        /** The refresh tokens. */
        @Getter(AccessLevel.PACKAGE)
        private final RefreshTokens tokens;

        /** The sign-in records. */
        @Getter(AccessLevel.PACKAGE)
        private final SignInSessions sessions;

        /** The failure counters, locks and session generations. */
        @Getter(AccessLevel.PACKAGE)
        private final SignInStates states;

        /** The one-time codes. */
        @Getter(AccessLevel.PACKAGE)
        private final OneTimeTokens codes;

        /** The federated links. */
        @Getter(AccessLevel.PACKAGE)
        private final FederatedLinks links;

        /**
         * Groups the stores.
         *
         * @param tokens   the refresh tokens.
         * @param sessions the sign-in records.
         * @param states   the failure counters, locks and session generations.
         * @param codes    the one-time codes.
         * @param links    the federated links.
         */
        public Leftovers(
            final RefreshTokens tokens, final SignInSessions sessions, final SignInStates states,
            final OneTimeTokens codes, final FederatedLinks links) {

            this.tokens = Objects.requireNonNull(tokens, "tokens");
            this.sessions = Objects.requireNonNull(sessions, "sessions");
            this.states = Objects.requireNonNull(states, "states");
            this.codes = Objects.requireNonNull(codes, "codes");
            this.links = Objects.requireNonNull(links, "links");
        }
    }
}
