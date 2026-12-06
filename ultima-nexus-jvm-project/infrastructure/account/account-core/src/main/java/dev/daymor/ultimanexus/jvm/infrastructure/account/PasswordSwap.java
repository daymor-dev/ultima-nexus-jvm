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
import java.util.Locale;
import java.util.Objects;

import org.jspecify.annotations.Nullable;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.account.Account;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountDirectory;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountEventType;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountMail;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountMailType;
import dev.daymor.ultimanexus.jvm.application.contract.account.InvalidAccountRequestException;
import dev.daymor.ultimanexus.jvm.application.contract.account.TokenResponse;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * The steps every change of the password of a signed-in account shares: replace the hash only if it is still the
 * one that was read, end the other sessions, hand the requesting device a fresh pair and tell the owner.
 *
 * {@snippet :
 *
 * Mono<TokenResponse> pair
 *     = swap.replace(account, hash, AccountEventType.PASSWORD_CHANGED).then(swap.freshPair(account));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class PasswordSwap {

    /** The directory of accounts. */
    private final AccountDirectory directory;

    /** Ends the sessions and opens the fresh one. */
    private final RefreshFamilies families;

    /** Sends the notice. */
    private final AccountMailer mailer;

    /** Runs the notice after the answer. */
    private final BackgroundWork background;

    /** The clock and the audit hook. */
    private final FlowSupport support;

    /** The audit hook. */
    private final AccountEventPublisher events;

    PasswordSwap(final AccountDirectory directory, final RefreshFamilies families, final FlowSupport support) {

        this.directory = Objects.requireNonNull(directory, "directory");
        this.families = Objects.requireNonNull(families, "families");
        this.mailer = support.getMailer();
        this.background = support.getBackground();
        this.support = support;
        this.events = new AccountEventPublisher(support.getEvents(), support.getClock());
    }

    Mono<Void> replace(
        final Account account, final @Nullable String expected, final String hash, final AccountEventType event) {

        return Lazily.mono(() -> directory.replacePasswordHash(account.id(), expected, hash))
            .filter(Boolean::booleanValue)
            .switchIfEmpty(Mono.error(() -> new InvalidAccountRequestException(
                List.of("The password changed in the meantime. Please try again."))))
            .then(Lazily.mono(() -> families.endAll(account.id())))
            .doOnSuccess(done -> events.publish(event, account.id()));
    }

    Mono<TokenResponse> freshPair(final Account account) {

        return Lazily.mono(() -> families.openContinuing(account, support.getClock().instant()));
    }

    Mono<Void> notice(final Account account, final Locale locale) {

        if (account.email() == null) {

            return Mono.empty();
        }
        return Mono.fromRunnable(
            () -> background.start(ReactorFlow.toFlow(mailer.send(new AccountMail(AccountMailType.PASSWORD_WAS_CHANGED,
                account.email(), account.username(), null, null, locale)))));
    }

    static List<String> context(final Account account) {

        return List.of(account.username(), Objects.toString(account.email(), ""));
    }
}
