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

import dev.daymor.ultimanexus.jvm.application.contract.statemachine.TransitionHistoryPort;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.statemachine.JdbcTransitionHistoryPort;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * Boot-context test proving the relational transition-history port is wired
 * when a {@link JdbcTemplate} is present and backs off when the application
 * supplies its own {@link TransitionHistoryPort}.
 *
 * @author Malcolm Rozé
 */
class StateMachineHistoryAutoConfigTest {

    /** Boot-context runner pre-loaded with the history auto-config. */
    private final ApplicationContextRunner runner
        = new ApplicationContextRunner().withConfiguration(AutoConfigurations.of(StateMachineHistoryAutoConfig.class));

    @Test
    void shouldRegisterJdbcHistoryPortWhenJdbcTemplatePresent() {

        runner.withUserConfiguration(JdbcTemplateConfig.class)
            .run(context -> assertThat(context).getBean(TransitionHistoryPort.class)
                .isInstanceOf(JdbcTransitionHistoryPort.class));
    }

    @Test
    void shouldBackOffWhenNoJdbcTemplatePresent() {

        runner.run(context -> assertThat(context).doesNotHaveBean(TransitionHistoryPort.class));
    }

    @Test
    void shouldBackOffWhenUserSuppliesOwnHistoryPort() {

        runner.withUserConfiguration(JdbcTemplateConfig.class, CustomHistoryPortConfig.class)
            .run(context -> assertThat(context).getBean(TransitionHistoryPort.class)
                .isNotInstanceOf(JdbcTransitionHistoryPort.class));
    }

    /**
     * Supplies a stub {@link JdbcTemplate} so the auto-config's
     * {@code @ConditionalOnBean(JdbcTemplate.class)} matches.
     *
     * @author Malcolm Rozé
     */
    @Configuration
    static class JdbcTemplateConfig {

        /**
         * Registers a bare {@link JdbcTemplate} with no data source — the
         * auto-config only needs its presence, never invokes it.
         *
         * @return the stub template.
         */
        @Bean
        JdbcTemplate jdbcTemplate() {

            return new JdbcTemplate(mock(DataSource.class));
        }
    }

    /**
     * Supplies an application-owned {@link TransitionHistoryPort} the
     * auto-config must defer to.
     *
     * @author Malcolm Rozé
     */
    @Configuration
    static class CustomHistoryPortConfig {

        /**
         * Registers a no-op custom history port.
         *
         * @return the custom port.
         */
        @Bean
        TransitionHistoryPort customHistoryPort() {

            return record -> {

                // no-op custom audit sink
            };
        }
    }
}
