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

import java.time.Clock;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

import org.mockito.Mockito;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ReactiveWebApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.transaction.reactive.TransactionalOperator;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.account.Account;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountDeletionListener;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountDirectory;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountMailComposer;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountStatus;
import dev.daymor.ultimanexus.jvm.application.contract.account.PasswordBlocklist;
import dev.daymor.ultimanexus.jvm.application.contract.notification.ReactiveNotificationPort;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ExpiryPolicies;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduledTaskPort;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * The infrastructure the account auto-configuration needs from an application, as mocks, and the variants that lack
 * one piece.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class AccountFixtures {

    /** The prefix of the module's properties. */
    static final String ACCOUNT = "ultima-nexus.account.";

    /** The mount path of the routes under the default API prefix. */
    static final String MOUNT = "/api/auth";

    /** The username of the test administrator. */
    static final String ADMIN = "admin";

    private AccountFixtures() {

        // Not instantiable
    }

    /**
     * The runner over the module's auto-configurations.
     *
     * @return a fresh runner.
     */
    static ReactiveWebApplicationContextRunner runner() {

        return new ReactiveWebApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(AccountReactiveStoresAutoConfig.class, AccountAutoConfig.class,
                AccountRetentionAutoConfig.class, AccountWebAutoConfig.class));
    }

    /**
     * An account to answer the creation of the administrator.
     *
     * @return the account.
     */
    static Account administrator() {

        return new Account(UUID.randomUUID(), ADMIN, null, AccountStatus.ACTIVE, "hash", Set.of(ADMIN), null);
    }

    /** Everything the module needs from the application's infrastructure, as mocks. */
    @Configuration(proxyBeanMethods = false)
    public static class Infrastructure {

        @Bean
        JwtEncoder encoder() {

            return Mockito.mock(JwtEncoder.class);
        }

        @Bean
        ReactiveNotificationPort port() {

            return Mockito.mock(ReactiveNotificationPort.class);
        }

        @Bean
        DatabaseClient client() {

            return Mockito.mock(DatabaseClient.class);
        }

        @Bean
        TransactionalOperator transactions() {

            return Mockito.mock(TransactionalOperator.class);
        }

        @Bean
        ScheduledTaskPort schedule() {

            return Mockito.mock(ScheduledTaskPort.class);
        }

        @Bean
        ExpiryPolicies policies() {

            return Mockito.mock(ExpiryPolicies.class);
        }

        @Bean
        Clock clock() {

            return Clock.systemUTC();
        }
    }

    /** The infrastructure without a way to sign the tokens. */
    @Configuration(proxyBeanMethods = false)
    public static class NoEncoder {

        @Bean
        ReactiveNotificationPort port() {

            return Mockito.mock(ReactiveNotificationPort.class);
        }

        @Bean
        DatabaseClient client() {

            return Mockito.mock(DatabaseClient.class);
        }

        @Bean
        TransactionalOperator transactions() {

            return Mockito.mock(TransactionalOperator.class);
        }
    }

    /** The infrastructure without a mail transport. */
    @Configuration(proxyBeanMethods = false)
    public static class NoMail {

        @Bean
        JwtEncoder encoder() {

            return Mockito.mock(JwtEncoder.class);
        }

        @Bean
        DatabaseClient client() {

            return Mockito.mock(DatabaseClient.class);
        }

        @Bean
        TransactionalOperator transactions() {

            return Mockito.mock(TransactionalOperator.class);
        }
    }

    /** The infrastructure without a database client. */
    @Configuration(proxyBeanMethods = false)
    public static class NoDatabase {

        @Bean
        JwtEncoder encoder() {

            return Mockito.mock(JwtEncoder.class);
        }

        @Bean
        ReactiveNotificationPort port() {

            return Mockito.mock(ReactiveNotificationPort.class);
        }
    }

    /** The application's hooks. */
    @Configuration(proxyBeanMethods = false)
    public static class Hooks {

        /** The application's policy. */
        static final AccountPolicy OWN_POLICY = new AccountPolicy() {};

        /** The application's composer. */
        static final AccountMailComposer OWN_COMPOSER = mail -> null;

        @Bean
        AccountPolicy policy() {

            return OWN_POLICY;
        }

        @Bean
        AccountMailComposer composer() {

            return OWN_COMPOSER;
        }

        @Bean
        PasswordBlocklist blocklist() {

            return "only the application knows this one"::equals;
        }
    }

    /** A directory with no accounts that accepts the administrator. */
    @Configuration(proxyBeanMethods = false)
    public static class EmptyDirectory {

        @Bean
        AccountDirectory directory() {

            final AccountDirectory directory = Mockito.mock(AccountDirectory.class);
            Mockito.when(directory.count()).thenReturn(ReactorFlow.toFlow(Mono.just(0L)));
            Mockito.when(directory.create(Mockito.any())).thenReturn(ReactorFlow.toFlow(Mono.just(administrator())));
            return directory;
        }
    }

    /** The application's own directory over its own entity. */
    @Configuration(proxyBeanMethods = false)
    public static class OwnDirectory {

        /** The application's directory. */
        static final AccountDirectory OWN_DIRECTORY = Mockito.mock(AccountDirectory.class);

        @Bean
        AccountDirectory directory() {

            return OWN_DIRECTORY;
        }
    }

    /** An application guard of the deletion, and a reactive transaction that records what runs inside it. */
    @Configuration(proxyBeanMethods = false)
    public static class RecordedDeletion {

        /** The event of a transaction that began. */
        static final String BEGIN = "begin";

        /** The event of a transaction that committed. */
        static final String COMMIT = "commit";

        /** The event of the work a deletion runs. */
        static final String WORK = "deletion";

        /** What the transaction and the work did, in order. */
        static final List<String> EVENTS = new CopyOnWriteArrayList<>();

        /** The application's guard. */
        static final AccountDeletionListener OWN_GUARD = new AccountDeletionListener() {};

        @Bean
        AccountDeletionListener guard() {

            return OWN_GUARD;
        }

        @Bean
        @Primary
        TransactionalOperator recordedTransactions() {

            final TransactionalOperator operator = Mockito.mock(TransactionalOperator.class);
            Mockito.when(operator.transactional(Mockito.<Mono<Void>>any())).thenAnswer(call -> {

                final Mono<Void> work = call.getArgument(0);

                return Mono.fromRunnable(() -> EVENTS.add(BEGIN)).then(work).doOnSuccess(done -> EVENTS.add(COMMIT));
            });
            return operator;
        }
    }
}
