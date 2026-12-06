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
import java.util.UUID;
import java.util.concurrent.Flow;

import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.account.Account;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountDirectory;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountEventOrigin;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountEventType;
import dev.daymor.ultimanexus.jvm.application.contract.account.FederatedLinks;
import dev.daymor.ultimanexus.jvm.application.contract.account.LastSignInMethodException;
import dev.daymor.ultimanexus.jvm.application.contract.account.LinkedProvider;
import dev.daymor.ultimanexus.jvm.application.contract.account.ProviderNotLinkedException;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Lists the providers an account signs in with and removes one of them.
 *
 * <p>
 * An account keeps a way to sign in: a password, or a link to another provider. A provider is
 * {@linkplain ProviderLink#removable() removable} only while that holds, and the removal itself checks it again in
 * one atomic step, so two removals racing for the last two providers cannot lock the owner out. Removing is a
 * sensitive action: it needs a sign-in recent enough, and a stale one is answered with the step-up challenge.
 * </p>
 *
 * {@snippet :
 *
 * Publishers.await(providers.remove(accountId, claims, "github"));
 * }
 *
 * @author Malcolm Rozé
 * @see    FederatedLinks#unlink(UUID, String)
 * @since  0.9.0
 */
public final class LinkedProviders {

    /** The directory of accounts. */
    private final AccountDirectory directory;

    /** The links. */
    private final FederatedLinks links;

    /** The proof a sensitive action asks for. */
    private final SensitiveAction sensitive;

    /** The audit hook. */
    private final AccountEventPublisher events;

    /**
     * Creates the service.
     *
     * @param directory the directory of accounts.
     * @param links     the links.
     * @param proof     the services that prove the owner's presence.
     * @param support   the codes, the mails, the background runner, the clock and the audit hook.
     */
    public LinkedProviders(
        final AccountDirectory directory, final FederatedLinks links, final Proof proof, final FlowSupport support) {

        this.directory = Objects.requireNonNull(directory, "directory");
        this.links = Objects.requireNonNull(links, "links");
        this.sensitive = new SensitiveAction(directory, proof.getSignIn(), proof.getStepUp());
        this.events = new AccountEventPublisher(support.getEvents(), support.getClock());
    }

    /**
     * Lists the providers of an account.
     *
     * {@snippet :
     *
     * Flow.Publisher<List<ProviderLink>> list = providers.of(accountId);
     * }
     *
     * @param  accountId the signed-in account.
     * @return           a publisher emitting one entry per linked identity, oldest first, or completing empty when
     *                   there is no such
     *                   account.
     */
    public Flow.Publisher<List<ProviderLink>> of(final UUID accountId) {

        return ReactorFlow.toFlow(ReactorFlow.toMono(directory.findById(accountId))
            .flatMap(
                account -> ReactorFlow.toMono(links.detailsOf(accountId)).map(details -> describe(account, details))));
    }

    /**
     * Removes a provider from an account.
     *
     * {@snippet :
     *
     * Flow.Publisher<Void> done = providers.remove(accountId, claims, "github");
     * }
     *
     * @param  accountId the signed-in account.
     * @param  claims    the claims of its access token, which must show a recent sign-in.
     * @param  provider  the provider's name as listed.
     * @return           a publisher completing once removed, failing with {@link ProviderNotLinkedException} when the
     *                   account has no link there and with {@link LastSignInMethodException} when it would be left
     *                   with no way to sign in.
     */
    public Flow.Publisher<Void> remove(final UUID accountId, final Map<String, Object> claims, final String provider) {

        Objects.requireNonNull(provider, "provider");

        return ReactorFlow.toFlow(sensitive.prove(accountId, claims, null)
            .flatMap(account -> ReactorFlow.toMono(links.unlink(account.id(), provider)).flatMap(removed -> {

                if (removed) {

                    events.publish(AccountEventType.FEDERATED_UNLINKED, account.id(), AccountEventOrigin.OWNER);
                    return Mono.<Void>empty();
                }
                return refusal(account, provider);
            })));
    }

    private Mono<Void> refusal(final Account account, final String provider) {

        return ReactorFlow.toMono(links.providersOf(account.id())).flatMap(linked -> {

            if (linked.contains(provider)) {

                return Mono.<Void>error(new LastSignInMethodException());
            }
            return Mono.<Void>error(new ProviderNotLinkedException());
        });
    }

    private static List<ProviderLink> describe(final Account account, final List<LinkedProvider> details) {

        final boolean removable
            = account.hasPassword() || details.stream().map(LinkedProvider::provider).distinct().count() > 1;

        return details.stream()
            .map(detail -> new ProviderLink(detail.provider(), detail.key(), detail.linkedAt(), removable))
            .toList();
    }
}
