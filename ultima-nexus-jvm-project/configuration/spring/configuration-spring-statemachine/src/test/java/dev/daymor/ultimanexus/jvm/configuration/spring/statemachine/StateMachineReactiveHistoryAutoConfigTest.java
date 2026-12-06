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

package dev.daymor.ultimanexus.jvm.configuration.spring.statemachine;

import javax.sql.DataSource;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.r2dbc.core.DatabaseClient;

import dev.daymor.ultimanexus.jvm.application.contract.statemachine.ReactiveTransitionHistoryPort;
import dev.daymor.ultimanexus.jvm.application.contract.statemachine.TransitionHistoryPort;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.statemachine.R2dbcTransitionHistoryPort;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * Boot-context test for the reactive transition-history wiring: an R2DBC-only application gets the R2DBC port
 * (and starts without a {@code JdbcTemplate}), an application with its own port keeps it, and a blocking port
 * is bridged when no reactive one exists.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class StateMachineReactiveHistoryAutoConfigTest {

    /** Boot-context runner pre-loaded with every history auto-config. */
    private final ApplicationContextRunner runner = new ApplicationContextRunner()
        .withConfiguration(AutoConfigurations.of(StateMachineR2dbcHistoryAutoConfig.class,
            StateMachineHistoryAutoConfig.class, StateMachineHistoryBridgeAutoConfig.class));

    @Test
    void shouldRegisterTheR2dbcPortWithoutJdbcTemplate() {

        runner.withUserConfiguration(DatabaseClientConfig.class)
            .run(context -> assertThat(context).hasSingleBean(ReactiveTransitionHistoryPort.class)
                .getBean(ReactiveTransitionHistoryPort.class)
                .isInstanceOf(R2dbcTransitionHistoryPort.class));
    }

    @Test
    void shouldRegisterBothPortsWhenBothClientsArePresent() {

        runner.withUserConfiguration(DatabaseClientConfig.class, JdbcTemplateConfig.class).run(context -> {

            assertThat(context).getBean(ReactiveTransitionHistoryPort.class)
                .isInstanceOf(R2dbcTransitionHistoryPort.class);
            assertThat(context).hasSingleBean(TransitionHistoryPort.class);
        });
    }

    @Test
    void shouldBridgeAnApplicationBlockingPortWhenNoReactiveOneExists() {

        runner.withUserConfiguration(DatabaseClientConfig.class, CustomBlockingPortConfig.class)
            .run(context -> assertThat(context).getBean(ReactiveTransitionHistoryPort.class)
                .isNotInstanceOf(R2dbcTransitionHistoryPort.class));
    }

    @Test
    void shouldKeepTheApplicationReactivePort() {

        runner.withUserConfiguration(DatabaseClientConfig.class, CustomReactivePortConfig.class)
            .run(context -> assertThat(context).hasSingleBean(ReactiveTransitionHistoryPort.class)
                .getBean(ReactiveTransitionHistoryPort.class)
                .isNotInstanceOf(R2dbcTransitionHistoryPort.class));
    }

    @Test
    void shouldBackOffWithNoDatabaseClientAndNoBlockingPort() {

        runner.run(context -> assertThat(context).doesNotHaveBean(ReactiveTransitionHistoryPort.class));
    }

    /**
     * Supplies a stub {@link DatabaseClient}.
     *
     * @author Malcolm Rozé
     */
    @Configuration
    static class DatabaseClientConfig {

        /**
         * A mocked client; the auto-config only needs its presence.
         *
         * @return the stub client.
         */
        @Bean
        DatabaseClient databaseClient() {

            return mock(DatabaseClient.class);
        }
    }

    /**
     * Supplies a stub {@link JdbcTemplate}.
     *
     * @author Malcolm Rozé
     */
    @Configuration
    static class JdbcTemplateConfig {

        /**
         * A bare template; the auto-config only needs its presence.
         *
         * @return the stub template.
         */
        @Bean
        JdbcTemplate jdbcTemplate() {

            return new JdbcTemplate(mock(DataSource.class));
        }
    }

    /**
     * Supplies an application-owned blocking port.
     *
     * @author Malcolm Rozé
     */
    @Configuration
    static class CustomBlockingPortConfig {

        /**
         * A no-op blocking port.
         *
         * @return the port.
         */
        @Bean
        TransitionHistoryPort customBlockingPort() {

            return record -> {

                // no-op custom audit sink
            };
        }
    }

    /**
     * Supplies an application-owned reactive port.
     *
     * @author Malcolm Rozé
     */
    @Configuration
    static class CustomReactivePortConfig {

        /**
         * A no-op reactive port.
         *
         * @return the port.
         */
        @Bean
        ReactiveTransitionHistoryPort customReactivePort() {

            return record -> subscriber -> {

                // never signals: only its type matters here
            };
        }
    }
}
