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

package dev.daymor.ultimanexus.jvm.configuration.spring.webflux.service;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.ReactiveTransactionManager;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.service.ReactiveWriteTransaction;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/** Tests for {@link ReactiveServiceAutoConfig}. */
class ReactiveServiceAutoConfigTest {

    /** The assertion label every case uses. */
    private static final String SEAM = "reactive write-transaction seam";

    /** Runner over the auto-configuration. */
    private final ApplicationContextRunner runner
        = new ApplicationContextRunner().withConfiguration(AutoConfigurations.of(ReactiveServiceAutoConfig.class));

    @Test
    void shouldRegisterTheSeamWhenTheApplicationHasTransactionManager() {

        runner.withUserConfiguration(TransactionManagerConfig.class)
            .run(context -> assertThat(context).as(SEAM).hasSingleBean(ReactiveWriteTransaction.class));
    }

    @Test
    void shouldStillRegisterTheSeamWhenThereIsNoTransactionalStore() {

        runner.run(context -> assertThat(context).as(SEAM).hasSingleBean(ReactiveWriteTransaction.class));
    }

    @Test
    void shouldBackOffWhenTheApplicationSuppliesItsOwnSeam() {

        runner.withUserConfiguration(CustomSeamConfig.class).run(context -> {

            assertThat(context).as(SEAM).hasSingleBean(ReactiveWriteTransaction.class);
            assertThat(context).as(SEAM).hasBean("customWriteTransaction");
        });
    }

    @Configuration(proxyBeanMethods = false)
    static class TransactionManagerConfig {

        @Bean
        ReactiveTransactionManager reactiveTransactionManager() {

            return mock(ReactiveTransactionManager.class);
        }
    }

    @Configuration(proxyBeanMethods = false)
    static class CustomSeamConfig {

        @Bean
        ReactiveWriteTransaction customWriteTransaction() {

            return new ReactiveWriteTransaction(null);
        }
    }
}
