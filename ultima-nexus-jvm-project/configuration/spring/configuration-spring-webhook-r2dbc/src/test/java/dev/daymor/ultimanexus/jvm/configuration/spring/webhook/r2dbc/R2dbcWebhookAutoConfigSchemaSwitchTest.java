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

package dev.daymor.ultimanexus.jvm.configuration.spring.webhook.r2dbc;

import io.r2dbc.spi.ConnectionFactory;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.webhook.ReactiveWebhookSchemaInitializer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * Proves ultima-nexus.webhook.initialize-schema decides whether the application creates the webhook registry and
 * delivery tables at startup: by default it
 * does, and with the switch off, because a generated migration chain owns the table, it does not.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class R2dbcWebhookAutoConfigSchemaSwitchTest {

    /** The switch under test. */
    private static final String SWITCH = "ultima-nexus.webhook.initialize-schema";

    /**
     * Every bean is lazy, which Boot's own lazy mode is not for a SmartInitializingSingleton: nothing runs its DDL
     * against the stand-in database, the initializer is only defined.
     */
    private final ApplicationContextRunner runner
        = new ApplicationContextRunner().withBean(ConnectionFactory.class, () -> mock(ConnectionFactory.class))
            .withInitializer(context -> context.addBeanFactoryPostProcessor(beans -> {

                for (final String name: beans.getBeanDefinitionNames()) {

                    beans.getBeanDefinition(name).setLazyInit(true);
                }
            }))
            .withConfiguration(AutoConfigurations.of(R2dbcWebhookAutoConfig.class));

    @Test
    void shouldCreateTheTablesByDefault() {

        runner.run(context -> assertThat(context).hasSingleBean(ReactiveWebhookSchemaInitializer.class));
    }

    @Test
    void shouldCreateTheTablesWhenTheSwitchIsOn() {

        runner.withPropertyValues(SWITCH + "=true")
            .run(context -> assertThat(context).hasSingleBean(ReactiveWebhookSchemaInitializer.class));
    }

    @Test
    void shouldLeaveTheTablesToTheMigrationsWhenTheSwitchIsOff() {

        runner.withPropertyValues(SWITCH + "=false")
            .run(context -> assertThat(context).hasNotFailed().doesNotHaveBean(ReactiveWebhookSchemaInitializer.class));
    }
}
