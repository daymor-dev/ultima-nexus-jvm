/*
 * Copyright (C) 2025 daymor.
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

import java.util.List;

import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.context.annotation.Configurations;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedHandoffStore;
import dev.daymor.ultimanexus.jvm.application.contract.security.ReactiveFederatedHandoffStore;
import dev.daymor.ultimanexus.jvm.infrastructure.account.store.JdbcFederatedHandoffStore;
import dev.daymor.ultimanexus.jvm.infrastructure.account.store.R2dbcFederatedHandoffStore;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The durable federated hand-off store is opt-in, follows the stack, yields to the application's own store and is
 * declared before the broker looks for one.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class AccountHandoffWiringTest {

    /** Switches the durable store on. */
    private static final String DURABLE = AccountFixtures.ACCOUNT + "federated.handoff-store=database";

    /** Names a store the module does not provide. */
    private static final String MEMORY = AccountFixtures.ACCOUNT + "federated.handoff-store=memory";

    @Test
    void shouldLeaveTheBrokersMemoryStoreAloneUnlessTheDatabaseIsChosen() {

        ServletAccountFixtures.runner()
            .withUserConfiguration(ServletAccountFixtures.Infrastructure.class)
            .run(context -> {

                assertThat(context).doesNotHaveBean(FederatedHandoffStore.class);
                assertThat(context).doesNotHaveBean(ReactiveFederatedHandoffStore.class);
            });
        AccountFixtures.runner().withUserConfiguration(AccountFixtures.Infrastructure.class).run(context -> {

            assertThat(context).doesNotHaveBean(FederatedHandoffStore.class);
            assertThat(context).doesNotHaveBean(ReactiveFederatedHandoffStore.class);
        });
    }

    @Test
    void shouldNotTreatAnyOtherValueAsTheDatabase() {

        ServletAccountFixtures.runner()
            .withUserConfiguration(ServletAccountFixtures.Infrastructure.class)
            .withPropertyValues(MEMORY)
            .run(context -> assertThat(context).doesNotHaveBean(FederatedHandoffStore.class));
    }

    @Test
    void shouldKeepTheCodesInTheDatabaseOnTheServletStackAndNeverDeclareTheReactiveStore() {

        ServletAccountFixtures.runner()
            .withUserConfiguration(ServletAccountFixtures.Infrastructure.class)
            .withPropertyValues(DURABLE)
            .run(context -> {

                assertThat(context).hasSingleBean(FederatedHandoffStore.class);
                assertThat(context).hasSingleBean(JdbcFederatedHandoffStore.class);
                assertThat(context).doesNotHaveBean(ReactiveFederatedHandoffStore.class);
            });
    }

    @Test
    void shouldKeepTheCodesInTheDatabaseOnTheReactiveStackAndNeverDeclareTheBlockingStore() {

        AccountFixtures.runner()
            .withUserConfiguration(AccountFixtures.Infrastructure.class)
            .withPropertyValues(DURABLE)
            .run(context -> {

                assertThat(context).hasSingleBean(ReactiveFederatedHandoffStore.class);
                assertThat(context).hasSingleBean(R2dbcFederatedHandoffStore.class);
                assertThat(context).doesNotHaveBean(FederatedHandoffStore.class);
            });
    }

    @Test
    void shouldYieldToTheStoreTheApplicationDeclares() {

        ServletAccountFixtures.runner()
            .withUserConfiguration(ServletAccountFixtures.Infrastructure.class, OwnStore.class)
            .withPropertyValues(DURABLE)
            .run(context -> {

                assertThat(context).hasSingleBean(FederatedHandoffStore.class);
                assertThat(context.getBean(FederatedHandoffStore.class)).isSameAs(OwnStore.STORE);
            });
    }

    @Test
    void shouldBeDeclaredBeforeTheBrokerDecidesWhetherItNeedsItsMemoryStore() throws ClassNotFoundException {

        // The broker is named by string in the module, so a rename of either configuration would otherwise leave
        // the order to chance (the sorter falls back to alphabetical order, which happens to put the account first).
        assertThat(AccountBlockingStoresAutoConfig.class.getAnnotation(AutoConfiguration.class).beforeName())
            .containsExactly(AccountHandoffNames.SERVLET_BROKER);
        assertThat(AccountReactiveStoresAutoConfig.class.getAnnotation(AutoConfiguration.class).beforeName())
            .containsExactly(AccountHandoffNames.REACTIVE_BROKER);
        final Class<?> servlet = Class.forName(AccountHandoffNames.SERVLET_BROKER, false, loader());
        final Class<?> reactive = Class.forName(AccountHandoffNames.REACTIVE_BROKER, false, loader());

        assertThat(sorted(servlet, AccountBlockingStoresAutoConfig.class))
            .containsExactly(AccountBlockingStoresAutoConfig.class, servlet);
        assertThat(sorted(reactive, AccountReactiveStoresAutoConfig.class))
            .containsExactly(AccountReactiveStoresAutoConfig.class, reactive);
    }

    private static ClassLoader loader() {

        return Thread.currentThread().getContextClassLoader();
    }

    private static List<Class<?>> sorted(final Class<?> broker, final Class<?> stores) {

        return List.of(Configurations.getClasses(AutoConfigurations.of(broker, stores)));
    }

    /** An application that keeps its hand-offs somewhere of its own. */
    @Configuration(proxyBeanMethods = false)
    static class OwnStore {

        /** The application's store. */
        static final FederatedHandoffStore STORE = Mockito.mock(FederatedHandoffStore.class);

        @Bean
        FederatedHandoffStore ownStore() {

            return STORE;
        }
    }
}
