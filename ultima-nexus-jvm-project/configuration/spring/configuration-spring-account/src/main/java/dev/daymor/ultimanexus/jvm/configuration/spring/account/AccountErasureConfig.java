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

package dev.daymor.ultimanexus.jvm.configuration.spring.account;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.support.TransactionOperations;

import dev.daymor.ultimanexus.jvm.application.contract.account.AccountErasure;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnedDataErasure;
import dev.daymor.ultimanexus.jvm.application.contract.security.ReactiveOwnedDataErasure;
import dev.daymor.ultimanexus.jvm.infrastructure.account.AccountErasures;

/**
 * The erasures an account deletion runs.
 *
 * <p>
 * Deletion runs the application's {@code AccountErasure} beans in declaration order. When the application has the
 * framework's owner erasure (the rows its {@code @OwnedBy} entities keep), that erasure runs first, so deleting an
 * account removes what the account owned without any further code. The deletion as a whole runs in the application's
 * transaction ({@link AccountTransactionConfig}); on the servlet stack the blocking erasure joins it, and still opens
 * its own where the deletion was wired without one, because the repositories that delete the rows refuse to run
 * outside a transaction and the rows of every owned entity go together or not at all.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Configuration(proxyBeanMethods = false)
class AccountErasureConfig {

    /**
     * The erasures a deletion runs.
     *
     * @param  erasures     the application's erasures.
     * @param  reactive     the framework's reactive owner erasure, if any.
     * @param  blocking     the framework's blocking owner erasure, if any.
     * @param  transactions the application's transactions, which the blocking owner erasure runs in when there are
     *                      any: the rows of every owned entity go together or not at all.
     * @return              the chain.
     */
    @Bean
    @ConditionalOnMissingBean
    AccountErasureChain ultimaNexusAccountErasures(
        final ObjectProvider<AccountErasure> erasures, final ObjectProvider<ReactiveOwnedDataErasure> reactive,
        final ObjectProvider<OwnedDataErasure> blocking, final ObjectProvider<TransactionOperations> transactions) {

        final List<AccountErasure> ordered = new ArrayList<>();
        final ReactiveOwnedDataErasure owned = reactive.getIfAvailable();
        final OwnedDataErasure ownedBlocking = blocking.getIfAvailable();

        if (owned != null) {

            ordered.add(AccountErasures.ownedBy(owned));
        } else if (ownedBlocking != null) {

            ordered.add(AccountErasures.ownedBy(ownedBlocking, inTransaction(transactions.getIfAvailable())));
        }
        erasures.orderedStream().forEach(ordered::add);
        return new AccountErasureChain(ordered);
    }

    private static Consumer<Runnable> inTransaction(final @Nullable TransactionOperations transactions) {

        if (transactions == null) {

            return Runnable::run;
        }
        return work -> transactions.executeWithoutResult(status -> work.run());
    }
}
