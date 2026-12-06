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
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import dev.daymor.ultimanexus.jvm.application.contract.statemachine.ReactiveTransitionHistoryPort;
import dev.daymor.ultimanexus.jvm.application.contract.statemachine.TransitionHistoryPort;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Auto-configuration adapting a blocking {@link TransitionHistoryPort} for a reactive application that has
 * no {@link ReactiveTransitionHistoryPort} of its own.
 *
 * <p>
 * The blocking port runs on a bounded-elastic worker, outside the transition's reactive transaction: the
 * history row is then not rolled back with a failed transition. It exists so an application that
 * supplied a blocking port keeps working; the R2DBC port (see {@link StateMachineR2dbcHistoryAutoConfig})
 * is the one that writes in the transition's transaction.
 * </p>
 *
 * {@snippet :
 *
 * // A TransitionHistoryPort bean and no ReactiveTransitionHistoryPort: the reactive use cases get this bridge.
 * }
 *
 * @author Malcolm Rozé
 * @see    StateMachineR2dbcHistoryAutoConfig
 * @since  0.9.0
 */
@AutoConfiguration(after = StateMachineHistoryAutoConfig.class)
public class StateMachineHistoryBridgeAutoConfig {

    /**
     * The bridge from the blocking history port.
     *
     * @param  blocking the application's blocking history port.
     * @return          a reactive port running it on a bounded-elastic worker.
     */
    @Bean
    @ConditionalOnBean(TransitionHistoryPort.class)
    @ConditionalOnMissingBean(ReactiveTransitionHistoryPort.class)
    public ReactiveTransitionHistoryPort ultimaNexusBridgedTransitionHistoryPort(final TransitionHistoryPort blocking) {

        return record -> ReactorFlow
            .toFlow(Mono.<Void>fromRunnable(() -> blocking.record(record)).subscribeOn(Schedulers.boundedElastic()));
    }
}
