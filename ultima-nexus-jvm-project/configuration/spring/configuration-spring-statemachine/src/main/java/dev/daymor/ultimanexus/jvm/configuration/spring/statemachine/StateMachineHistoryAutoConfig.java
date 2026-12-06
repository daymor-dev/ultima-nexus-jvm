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

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.JdbcTemplate;

import dev.daymor.ultimanexus.jvm.application.contract.statemachine.TransitionHistoryPort;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.statemachine.JdbcTransitionHistoryPort;

/**
 * Spring Boot auto-configuration that registers the relational
 * {@link TransitionHistoryPort} backend the generated guarded-transition
 * code injects when an entity declares {@code @StateMachine(history = true)}.
 *
 * <p>
 * The port is wired only when a {@link JdbcTemplate} is present (any JPA /
 * JDBC starter publishes one) and the application has not supplied its own
 * {@link TransitionHistoryPort} bean — so an application can redirect the
 * audit trail to a different store simply by declaring its own port. The
 * default backend appends to a shared {@code transition_history} table; the
 * application owns that table's schema (the framework's migration support
 * can generate it).
 * </p>
 *
 * {@snippet :
 * // No configuration needed — declaring @StateMachine(history = true) on an
 * // entity backed by a JDBC data source wires this port automatically.
 * }
 *
 * @author Malcolm Rozé
 * @see    JdbcTransitionHistoryPort
 * @since  0.9.0
 */
@AutoConfiguration(afterName = "org.springframework.boot.jdbc.autoconfigure.JdbcTemplateAutoConfiguration")
@ConditionalOnClass(JdbcTemplate.class)
public class StateMachineHistoryAutoConfig {

    /**
     * Registers the relational transition-history port over the
     * application's {@link JdbcTemplate}, unless the application supplies
     * its own {@link TransitionHistoryPort}.
     *
     * @param  jdbcTemplate the application's JDBC template.
     * @return              the relational history port.
     */
    @Bean
    @ConditionalOnBean(JdbcTemplate.class)
    @ConditionalOnMissingBean(TransitionHistoryPort.class)
    public TransitionHistoryPort ultimaNexusTransitionHistoryPort(final JdbcTemplate jdbcTemplate) {

        return new JdbcTransitionHistoryPort(jdbcTemplate);
    }
}
