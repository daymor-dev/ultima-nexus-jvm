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
import org.springframework.r2dbc.core.DatabaseClient;

import dev.daymor.ultimanexus.jvm.application.contract.statemachine.ReactiveTransitionHistoryPort;
import dev.daymor.ultimanexus.jvm.application.contract.statemachine.TransitionHistoryPort;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.statemachine.R2dbcTransitionHistoryPort;

/**
 * Auto-configuration registering the R2DBC {@link ReactiveTransitionHistoryPort} for
 * {@code @StateMachine(history = true)} on a reactive application.
 *
 * <p>
 * The port writes through the application's {@link DatabaseClient}, so inside a generated reactive
 * transition it joins the transition's transaction: a rolled-back transition leaves no history row. It needs
 * no {@code JdbcTemplate}, so an R2DBC-only application starts. It backs off when the application declares
 * its own {@link ReactiveTransitionHistoryPort}, and also when it declares its own blocking
 * {@link TransitionHistoryPort}, which {@link StateMachineHistoryBridgeAutoConfig} then adapts: an
 * application that redirected its audit trail keeps doing so.
 * </p>
 *
 * {@snippet :
 *
 * // @StateMachine(history = true) on a @PersistR2dbc entity; nothing else to declare.
 * }
 *
 * @author Malcolm Rozé
 * @see    StateMachineHistoryAutoConfig
 * @since  0.9.0
 */
@AutoConfiguration(before = StateMachineHistoryAutoConfig.class, afterName = {
    "org.springframework.boot.r2dbc.autoconfigure.R2dbcAutoConfiguration",
    "org.springframework.boot.data.r2dbc.autoconfigure.DataR2dbcAutoConfiguration"
})
@ConditionalOnClass(DatabaseClient.class)
public class StateMachineR2dbcHistoryAutoConfig {

    /**
     * The R2DBC history port.
     *
     * @param  databaseClient the application's R2DBC client.
     * @return                the port writing in the transition's transaction.
     */
    @Bean
    @ConditionalOnBean(DatabaseClient.class)
    @ConditionalOnMissingBean({
        ReactiveTransitionHistoryPort.class, TransitionHistoryPort.class
    })
    public ReactiveTransitionHistoryPort ultimaNexusReactiveTransitionHistoryPort(final DatabaseClient databaseClient) {

        return new R2dbcTransitionHistoryPort(databaseClient);
    }
}
