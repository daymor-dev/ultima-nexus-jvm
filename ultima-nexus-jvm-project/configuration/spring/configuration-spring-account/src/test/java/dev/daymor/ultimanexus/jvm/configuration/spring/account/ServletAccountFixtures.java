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
import java.util.concurrent.CopyOnWriteArrayList;

import org.jspecify.annotations.Nullable;
import org.mockito.Mockito;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionOperations;

import dev.daymor.ultimanexus.jvm.adapter.input.web.account.mvc.MvcSessionController;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountDeletionListener;
import dev.daymor.ultimanexus.jvm.application.contract.notification.NotificationPort;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ExpiryPolicies;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduledTaskPort;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnedDataErasure;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnedEntityEraser;

/**
 * The infrastructure the account auto-configuration needs from a servlet application, as mocks, and the variants that
 * lack one piece.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class ServletAccountFixtures {

    /** The event of a transaction that began. */
    static final String BEGIN = "begin";

    /** The event of a transaction that committed. */
    static final String COMMIT = "commit";

    /** The event of the owner erasure. */
    static final String ERASE = "erase";

    /** The event of the work a deletion runs. */
    static final String WORK = "deletion";

    /** What the transaction and the owner erasure did, in order. */
    static final List<String> EVENTS = new CopyOnWriteArrayList<>();

    private ServletAccountFixtures() {

        // Not instantiable
    }

    /**
     * The runner over the module's auto-configurations, on a servlet application.
     *
     * @return a fresh runner.
     */
    static WebApplicationContextRunner runner() {

        return new WebApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(AccountBlockingStoresAutoConfig.class, AccountAutoConfig.class,
                AccountRetentionAutoConfig.class, AccountWebAutoConfig.class));
    }

    /** Everything the module needs from a servlet application's infrastructure, as mocks. */
    @Configuration(proxyBeanMethods = false)
    public static class Infrastructure {

        @Bean
        JwtEncoder encoder() {

            return Mockito.mock(JwtEncoder.class);
        }

        @Bean
        NotificationPort port() {

            return Mockito.mock(NotificationPort.class);
        }

        @Bean
        JdbcClient client() {

            return Mockito.mock(JdbcClient.class);
        }

        @Bean
        TransactionOperations transactions() {

            return Mockito.mock(TransactionOperations.class);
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

    /** The infrastructure without a mail transport. */
    @Configuration(proxyBeanMethods = false)
    public static class NoMail {

        @Bean
        JwtEncoder encoder() {

            return Mockito.mock(JwtEncoder.class);
        }

        @Bean
        JdbcClient client() {

            return Mockito.mock(JdbcClient.class);
        }

        @Bean
        TransactionOperations transactions() {

            return Mockito.mock(TransactionOperations.class);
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
        NotificationPort port() {

            return Mockito.mock(NotificationPort.class);
        }
    }

    /** An application controller that replaces the module's session routes. */
    @Configuration(proxyBeanMethods = false)
    public static class OwnSessionRoutes {

        /** The application's controller. */
        static final MvcSessionController OWN = Mockito.mock(MvcSessionController.class);

        @Bean
        MvcSessionController sessions() {

            return OWN;
        }
    }

    /** An application whose transactions and owner erasure record what they do. */
    @Configuration(proxyBeanMethods = false)
    public static class RecordedErasure {

        @Bean
        @Primary
        TransactionOperations recordedTransactions() {

            return new TransactionOperations() {

                @Override
                public <T> @Nullable T execute(final TransactionCallback<T> action) {

                    EVENTS.add(BEGIN);

                    try {

                        return action.doInTransaction(Mockito.mock(TransactionStatus.class));
                    } finally {

                        EVENTS.add(COMMIT);
                    }
                }
            };
        }

        @Bean
        OwnedDataErasure ownedDataErasure() {

            return new OwnedDataErasure(List.of(new OwnedEntityEraser() {

                @Override
                public String entityName() {

                    return "Note";
                }

                @Override
                public long erase(final Object owner) {

                    EVENTS.add(ERASE);
                    return 1;
                }
            }));
        }
    }

    /** An application guard of the deletion. */
    @Configuration(proxyBeanMethods = false)
    public static class DeletionGuard {

        /** The application's guard. */
        static final AccountDeletionListener OWN_GUARD = new AccountDeletionListener() {};

        @Bean
        AccountDeletionListener guard() {

            return OWN_GUARD;
        }
    }
}
