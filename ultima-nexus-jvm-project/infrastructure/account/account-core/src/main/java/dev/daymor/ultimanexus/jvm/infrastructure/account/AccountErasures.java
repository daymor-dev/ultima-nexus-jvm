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

import java.util.Objects;
import java.util.function.Consumer;

import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.account.AccountErasure;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnedDataErasure;
import dev.daymor.ultimanexus.jvm.application.contract.security.ReactiveOwnedDataErasure;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Bridges account deletion to the framework's erasure of everything an owner owns.
 *
 * <p>
 * An application that marks its rows with the ownership and personal-data annotations has one bean that erases the
 * rows of every owned entity of an owner, in an order the foreign keys accept. These bridges hand it the account
 * as the owner, so deleting an account removes what it owns without a list of tables that would drift.
 * </p>
 *
 * {@snippet :
 *
 * AccountErasure erasure = AccountErasures.ownedBy(reactiveOwnedDataErasure);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class AccountErasures {

    /** The name of the erasure argument. */
    private static final String ERASURE = "erasure";

    private AccountErasures() {

        // Not instantiable
    }

    /**
     * An erasure that removes nothing, for an application that owns no rows.
     *
     * {@snippet :
     *
     * AccountErasure none = AccountErasures.none();
     * }
     *
     * @return an erasure that completes at once.
     */
    public static AccountErasure none() {

        return accountId -> ReactorFlow.toFlow(Mono.empty());
    }

    /**
     * Erases through the reactive owner erasure, in the subscriber's transaction.
     *
     * {@snippet :
     *
     * AccountErasure erasure = AccountErasures.ownedBy(reactiveOwnedDataErasure);
     * }
     *
     * @param  erasure the framework's reactive owner erasure.
     * @return         an erasure that owner-erases the account's identifier.
     */
    public static AccountErasure ownedBy(final ReactiveOwnedDataErasure erasure) {

        Objects.requireNonNull(erasure, ERASURE);

        return accountId -> ReactorFlow.toFlow(ReactorFlow.toMono(erasure.eraseAll(accountId.toString())).then());
    }

    /**
     * Erases through the blocking owner erasure, on the subscribing thread so a transaction bound to it applies. The
     * rows are erased in whatever transaction the caller has bound; use
     * {@link #ownedBy(OwnedDataErasure, Consumer)} to have one opened around the erasure.
     *
     * {@snippet :
     *
     * AccountErasure erasure = AccountErasures.ownedBy(ownedDataErasure);
     * }
     *
     * @param  erasure the framework's owner erasure.
     * @return         an erasure that owner-erases the account's identifier.
     */
    public static AccountErasure ownedBy(final OwnedDataErasure erasure) {

        return ownedBy(erasure, Runnable::run);
    }

    /**
     * Erases through the blocking owner erasure inside a transaction. The erasure of every owned entity is one unit:
     * either all of the owner's rows go or none, and a repository that refuses to delete outside a transaction is
     * given one.
     *
     * {@snippet :
     *
     * AccountErasure erasure
     *     = AccountErasures.ownedBy(ownedDataErasure, work -> transactions.executeWithoutResult(status -> work.run()));
     * }
     *
     * @param  erasure     the framework's owner erasure.
     * @param  transaction runs the work it is given inside a transaction on the calling thread, and lets what the work
     *                     throws reach the caller after rolling back.
     * @return             an erasure that owner-erases the account's identifier.
     */
    public static AccountErasure ownedBy(final OwnedDataErasure erasure, final Consumer<Runnable> transaction) {

        Objects.requireNonNull(erasure, ERASURE);
        Objects.requireNonNull(transaction, "transaction");

        return accountId -> ReactorFlow
            .toFlow(Mono.fromRunnable(() -> transaction.accept(() -> erasure.eraseAll(accountId.toString()))));
    }
}
