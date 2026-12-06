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
import java.util.concurrent.Flow;

import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.account.Account;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountDeletionListener;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountDeletionRefusedException;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountDirectory;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountStatus;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Refuses to delete the last active account that holds a role, so a deployment cannot lock itself out of an
 * administrator it can no longer create.
 *
 * <p>
 * The account module asks the guard before it changes anything, inside the deletion's transaction, with the account row
 * locked and every other deletion waiting. A refusal therefore leaves the person signed in and the data as it was, and
 * two holders deleted at the same moment cannot both be told that the other remains: the second guard runs after the
 * first deletion committed. The refusal is answered {@code 409} under {@value #CODE}. An account that does not hold the
 * role, or cannot sign in anyway, passes without a query.
 * </p>
 *
 * {@snippet :
 *
 * AccountDeletionListener guard = new KeepOneWithRole(directory, "ADMIN");
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class KeepOneWithRole implements AccountDeletionListener {

    /** The code the refusal is reported under, which clients branch on. */
    public static final String CODE = "last_administrator";

    /** What the refused caller is told. */
    public static final String MESSAGE = "The last administrator cannot be deleted.";

    /** Counts the other holders of the role. */
    private final AccountDirectory directory;

    /** The role of which one holder must remain. */
    private final String role;

    /**
     * Creates the guard.
     *
     * @param  directory                the directory that counts the other holders.
     * @param  role                     the role of which one active holder must remain, not blank.
     * @throws IllegalArgumentException when the role is blank.
     */
    public KeepOneWithRole(final AccountDirectory directory, final String role) {

        this.directory = Objects.requireNonNull(directory, "directory");

        if (Objects.requireNonNull(role, "role").isBlank()) {

            throw new IllegalArgumentException("the role to keep one holder of must not be blank");
        }
        this.role = role.strip();
    }

    @Override
    public Flow.Publisher<Void> beforeDelete(final Account account) {

        if (account.status() != AccountStatus.ACTIVE || !account.roles().contains(role)) {

            return AccountDeletionListener.super.beforeDelete(account);
        }
        final Mono<Void> checked
            = Mono.defer(() -> ReactorFlow.toMono(directory.countActiveWithRole(role, account.id())))
                .filter(others -> others == 0)
                .flatMap(none -> Mono.error(new AccountDeletionRefusedException(CODE, MESSAGE)));

        return ReactorFlow.toFlow(checked);
    }
}
