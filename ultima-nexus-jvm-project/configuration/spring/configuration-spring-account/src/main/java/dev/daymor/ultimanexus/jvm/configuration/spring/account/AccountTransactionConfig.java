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

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.reactive.TransactionalOperator;
import org.springframework.transaction.support.TransactionOperations;

import dev.daymor.ultimanexus.jvm.infrastructure.account.AccountTransaction;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * The transaction an account deletion runs in: the application's own, on the stack it runs on.
 *
 * <p>
 * The deletion needs the same transaction the account stores need, because it holds its locks there: a
 * {@code TransactionOperations} on the servlet stack and a {@code TransactionalOperator} on the reactive one. A
 * missing one fails start-up naming it. The default isolation of the database (READ COMMITTED on PostgreSQL) is what
 * lets a guard see the committed result of the deletion before it.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Configuration(proxyBeanMethods = false)
class AccountTransactionConfig {

    /** The remedy for a missing transaction. */
    private static final String REMEDY
        = "declare a transaction manager, or declare the AccountTransaction bean yourself";

    /** The transaction of a servlet application. */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
    static class Servlet {

        /**
         * The deletion's transaction, blocking on the calling thread.
         *
         * @param  transactions the application's transactions.
         * @return              the transaction.
         */
        @Bean
        @ConditionalOnMissingBean
        AccountTransaction ultimaNexusAccountTransaction(final ObjectProvider<TransactionOperations> transactions) {

            final TransactionOperations operations
                = AccountRequirements.require(transactions, "TransactionOperations for the account deletion", REMEDY);

            return AccountTransaction.blocking(work -> operations.executeWithoutResult(status -> work.run()));
        }
    }

    /** The transaction of a reactive application. */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.REACTIVE)
    static class Reactive {

        /**
         * The deletion's transaction, in the subscriber's reactive transaction.
         *
         * @param  transactions the application's reactive transactions.
         * @return              the transaction.
         */
        @Bean
        @ConditionalOnMissingBean
        AccountTransaction ultimaNexusAccountTransaction(final ObjectProvider<TransactionalOperator> transactions) {

            final TransactionalOperator operator
                = AccountRequirements.require(transactions, "TransactionalOperator for the account deletion", REMEDY);

            return work -> ReactorFlow.toFlow(operator.transactional(ReactorFlow.toMono(work)));
        }
    }
}
