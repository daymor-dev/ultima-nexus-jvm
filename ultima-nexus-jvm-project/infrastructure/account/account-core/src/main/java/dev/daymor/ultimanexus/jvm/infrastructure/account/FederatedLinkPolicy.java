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

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.Flow;

import org.jspecify.annotations.Nullable;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.account.Account;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountConflictException;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountDirectory;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountEventOrigin;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountEventType;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountStatus;
import dev.daymor.ultimanexus.jvm.application.contract.account.FederatedLinks;
import dev.daymor.ultimanexus.jvm.application.contract.account.NewAccount;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedAccountLinker;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedIdentity;
import dev.daymor.ultimanexus.jvm.application.contract.security.LinkedAccount;
import dev.daymor.ultimanexus.jvm.application.contract.security.Principal;
import dev.daymor.ultimanexus.jvm.application.contract.security.ReactiveFederatedAccountLinker;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Decides which local account a federated sign-in opens, and when it may link or create one.
 *
 * <p>
 * Four rules, in this order:
 * </p>
 * <ol>
 * <li>An identity that is already linked opens its account, and only that account, whatever address the provider
 * now reports. A disabled or unconfirmed account stays closed.</li>
 * <li>An identity with a provider-<em>verified</em> address that an active account holds with a <em>confirmed</em>
 * address is linked to that account.</li>
 * <li>A provider-verified address nobody holds creates a new active account, if registration is open.</li>
 * <li>An unverified or missing address never links and never creates an account <em>with that address</em>: a
 * provider that lets anyone claim an address must not be able to take over the account of whoever owns it. Unless
 * the application opted in with {@link AccountPolicy#emaillessFederatedAllowed()}, the sign-in is refused. With the
 * opt-in, and registration open, a new <em>emailless</em> account is created for the identity: the address is
 * neither looked up nor stored, so it can match no existing account. The owner adds a confirmed address later with
 * the change-address journey (OpenID Connect Core 1.0 section 5.7 and the 2026 advisories on email-based linking
 * agree that an unverified {@code email} must never identify an account).</li>
 * </ol>
 *
 * <p>
 * An account that holds the address but has not confirmed it is not linked either: its address is a claim made by
 * whoever registered it. Returning no account refuses the sign-in, as the framework's linker contract says.
 * </p>
 *
 * {@snippet :
 *
 * ReactiveFederatedAccountLinker linker = new FederatedLinkPolicy(directory, links, accountPolicy, support);
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveFederatedAccountLinker
 * @since  0.9.0
 */
public final class FederatedLinkPolicy implements ReactiveFederatedAccountLinker {

    /** How many names are tried when a generated username is taken. */
    private static final int NAME_ATTEMPTS = 5;

    /** The longest base of a generated username, leaving room for a suffix. */
    private static final int NAME_BASE_LENGTH = 40;

    /** Bytes of the random suffix of a generated username. */
    private static final int SUFFIX_BYTES = 3;

    /** The username used when the address gives nothing usable. */
    private static final String FALLBACK_NAME = "user";

    /** Randomness for generated usernames. */
    private static final SecureRandom RANDOM = new SecureRandom();

    /** The directory of accounts. */
    private final AccountDirectory directory;

    /** The links. */
    private final FederatedLinks links;

    /** What the application decides about accounts. */
    private final AccountPolicy policy;

    /** The clock. */
    private final Clock clock;

    /** The audit hook. */
    private final AccountEventPublisher events;

    /** Tells the holder of an address that a provider was linked to it. */
    private final LinkNotice notice;

    /**
     * Creates the policy.
     *
     * @param directory the directory of accounts.
     * @param links     the links.
     * @param policy    what the application decides about accounts.
     * @param support   the mails, the background runner, the clock and the audit hook.
     */
    public FederatedLinkPolicy(
        final AccountDirectory directory, final FederatedLinks links, final AccountPolicy policy,
        final FlowSupport support) {

        this.directory = Objects.requireNonNull(directory, "directory");
        this.links = Objects.requireNonNull(links, "links");
        this.policy = Objects.requireNonNull(policy, "policy");
        this.clock = support.getClock();
        this.events = new AccountEventPublisher(support.getEvents(), support.getClock());
        this.notice = new LinkNotice(support.getMailer(), support.getBackground());
    }

    @Override
    public Flow.Publisher<LinkedAccount> link(final FederatedIdentity identity) {

        return ReactorFlow.toFlow(resolve(identity).map(account -> linked(account, identity)));
    }

    /**
     * The same decision for the blocking stack.
     *
     * {@snippet :
     *
     * FederatedAccountLinker blocking = policy.blocking();
     * }
     *
     * @return a linker that waits for the decision and answers {@code null} to refuse.
     */
    public FederatedAccountLinker blocking() {

        return identity -> ReactorFlow.toMono(link(identity)).block();
    }

    private Mono<Account> resolve(final FederatedIdentity identity) {

        return ReactorFlow.toMono(links.findAccount(identity.key()))
            .map(Optional::of)
            .defaultIfEmpty(Optional.empty())
            .flatMap(linked -> {

                if (linked.isPresent()) {

                    return ReactorFlow.toMono(directory.findById(linked.get())).filter(FederatedLinkPolicy::mayOpen);
                }
                return byAddress(identity);
            });
    }

    private Mono<Account> byAddress(final FederatedIdentity identity) {

        final String email = identity.email();

        if (!identity.emailVerified() || email == null || email.isBlank()) {

            return createEmailless(identity);
        }
        return ReactorFlow.toMono(directory.findByEmail(email))
            .map(Optional::of)
            .defaultIfEmpty(Optional.empty())
            .flatMap(holder -> {

                if (holder.isPresent()) {

                    return linkToHolder(holder.get(), identity);
                }
                return createFor(identity, email);
            });
    }

    private Mono<Account> createEmailless(final FederatedIdentity identity) {

        if (!policy.emaillessFederatedAllowed() || !policy.registrationOpen()) {

            return Mono.empty();
        }
        return createWithName(identity, null, 0).flatMap(created -> attach(created, identity, false)
            .doOnNext(account -> events.publish(AccountEventType.FEDERATED_ACCOUNT_CREATED, account.id())));
    }

    private Mono<Account> linkToHolder(final Account holder, final FederatedIdentity identity) {

        if (!mayOpen(holder) || holder.emailVerifiedAt() == null) {

            return Mono.empty();
        }
        return attach(holder, identity, true);
    }

    private Mono<Account> createFor(final FederatedIdentity identity, final String email) {

        if (!policy.registrationOpen()) {

            return Mono.empty();
        }
        return createWithName(identity, email, 0).flatMap(created -> attach(created, identity, false)
            .doOnNext(account -> events.publish(AccountEventType.FEDERATED_ACCOUNT_CREATED, account.id())));
    }

    private Mono<Account> createWithName(
        final FederatedIdentity identity, final @Nullable String email, final int attempt) {

        final String username = candidate(email, attempt);

        return ReactorFlow
            .toMono(directory.create(
                new NewAccount(username, email, AccountStatus.ACTIVE, null, policy.defaultRoles(), confirmedAt(email))))
            .onErrorResume(AccountConflictException.class, clash -> {

                if (attempt + 1 >= NAME_ATTEMPTS) {

                    return Mono.error(clash);
                }
                return heldBy(email).switchIfEmpty(Mono.defer(() -> createWithName(identity, email, attempt + 1)));
            });
    }

    private Mono<Account> attach(final Account account, final FederatedIdentity identity, final boolean tellHolder) {

        return ReactorFlow.toMono(links.link(account.id(), identity.provider(), identity.key())).flatMap(made -> {

            if (made) {

                events.publish(AccountEventType.FEDERATED_LINKED, account.id(), AccountEventOrigin.SIGN_IN);

                if (tellHolder) {

                    notice.tell(account, identity);
                }
                return Mono.just(account);
            }
            return ReactorFlow.toMono(links.findAccount(identity.key()))
                .flatMap(owner -> ReactorFlow.toMono(directory.findById(owner)))
                .filter(owner -> owner.id().equals(account.id()) && mayOpen(owner));
        });
    }

    private @Nullable Instant confirmedAt(final @Nullable String email) {

        if (email == null) {

            return null;
        }
        return clock.instant();
    }

    private Mono<Account> heldBy(final @Nullable String email) {

        if (email == null) {

            return Mono.empty();
        }
        return ReactorFlow.toMono(directory.findByEmail(email));
    }

    private String candidate(final @Nullable String email, final int attempt) {

        if (email == null) {

            return emaillessName();
        }
        final int at = email.indexOf('@');
        final String local = email.substring(0, Math.max(at, 0)).replaceAll("[^A-Za-z0-9._-]", "");
        String base = local.substring(0, Math.min(local.length(), NAME_BASE_LENGTH));

        if (base.isEmpty() || policy.usernameViolation(base).isPresent()) {

            base = FALLBACK_NAME;
        }

        if (attempt == 0) {

            return base;
        }
        final byte[] suffix = new byte[SUFFIX_BYTES];
        RANDOM.nextBytes(suffix);

        return base + "-" + HexFormat.of().formatHex(suffix);
    }

    private static String emaillessName() {

        final byte[] suffix = new byte[SUFFIX_BYTES];
        RANDOM.nextBytes(suffix);

        return FALLBACK_NAME + "-" + HexFormat.of().formatHex(suffix);
    }

    private static LinkedAccount linked(final Account account, final FederatedIdentity identity) {

        return LinkedAccount.of(
            new Principal(account.id().toString(), account.username(), account.roles(), identity.claims()), account);
    }

    private static boolean mayOpen(final Account account) {

        return account.status() == AccountStatus.ACTIVE;
    }
}
