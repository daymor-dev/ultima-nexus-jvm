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
import java.util.Optional;
import java.util.concurrent.Flow;
import java.util.function.BiFunction;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.account.Account;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountDeletionListener;

/**
 * Consults the application's deletion listeners one after another, each only once the one before finished.
 *
 * <p>
 * An account that is already gone has no guard to ask and nothing to clean up, so the listeners are skipped.
 * </p>
 *
 * {@snippet :
 *
 * Mono<Void> allowed = new DeletionHooks(listeners).before(Optional.of(account));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class DeletionHooks {

    /** The listeners, in the order they are consulted. */
    private final List<AccountDeletionListener> listeners;

    /**
     * Creates the hooks.
     *
     * @param listeners the listeners, in order.
     */
    DeletionHooks(final List<AccountDeletionListener> listeners) {

        this.listeners = List.copyOf(listeners);
    }

    /**
     * Asks every guard.
     *
     * @param  locked the account read under its lock, if it still exists.
     * @return        a publisher completing when no guard objected, or failing with the first refusal.
     */
    Mono<Void> before(final Optional<Account> locked) {

        return each(locked, AccountDeletionListener::beforeDelete);
    }

    /**
     * Runs every after hook.
     *
     * @param  locked the account as it was before, if it existed.
     * @return        a publisher completing once every hook did.
     */
    Mono<Void> after(final Optional<Account> locked) {

        return each(locked, AccountDeletionListener::afterDelete);
    }

    private Mono<Void> each(
        final Optional<Account> locked, final BiFunction<AccountDeletionListener, Account, Flow.Publisher<Void>> hook) {

        return Mono.justOrEmpty(locked)
            .flatMapMany(account -> Flux.fromIterable(listeners)
                .concatMap(listener -> Lazily.mono(() -> hook.apply(listener, account))))
            .then();
    }
}
